package com.apptransmissor.app.transmit

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Descoberta de dispositivos na mesma rede Wi-Fi, combinando:
 *  1. Google Cast SDK / MediaRouter — encontra o Chromecast integrado das TVs TCL;
 *  2. NSD (mDNS) — encontra o receptor leve do AppTransmissor aberto na TV.
 */
class DeviceDiscovery(private val context: Context) {

    private val appContext = context.applicationContext
    private val nsdManager: NsdManager? =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val mediaRouter: MediaRouter = MediaRouter.getInstance(appContext)

    private val _devices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredDevice>> = _devices.asStateFlow()

    private val localServices = linkedMapOf<String, DiscoveredDevice>()
    private val castRoutes = linkedMapOf<String, DiscoveredDevice>()
    private val castRouteById = mutableMapOf<String, MediaRouter.RouteInfo>()
    private var started = false

    // ------------------------------------------------------------------- NSD

    private val discoveryListener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(serviceType: String) {}
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            // Alguns roteadores/ROMs falham na primeira tentativa; tenta de novo.
            scheduleNsdRetry()
        }
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        override fun onDiscoveryStopped(serviceType: String) {}

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            runCatching { resolve(serviceInfo) }
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            localServices.entries.removeIf { it.value.name == serviceInfo.serviceName }
            rebuild()
        }
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var nsdRetries = 0
    private var retrying = false

    private fun scheduleNsdRetry() {
        if (retrying || nsdRetries >= NSD_RETRIES || !started) return
        retrying = true
        nsdRetries++
        handler.postDelayed({
            retrying = false
            if (!started) return@postDelayed
            runCatching {
                nsdManager?.stopServiceDiscovery(discoveryListener)
                nsdManager?.discoverServices(
                    CastConstants.LOCAL_SERVICE_TYPE,
                    NsdManager.PROTOCOL_DNS_SD,
                    discoveryListener
                )
            }
        }, NSD_RETRY_DELAY_MS)
    }

    private fun resolve(serviceInfo: NsdServiceInfo) {
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceResolved(info: NsdServiceInfo) {
                val host = info.host?.hostAddress ?: return
                val name = info.serviceName ?: "TV"
                val device = DiscoveredDevice(
                    id = "local-$host:${info.port}",
                    name = name,
                    host = host,
                    port = info.port,
                    type = DeviceType.LOCAL
                )
                localServices[device.id] = device
                rebuild()
            }
        }
        runCatching { nsdManager?.resolveService(serviceInfo, listener) }
    }

    // ------------------------------------------------------------------ Cast

    private val castSelector: MediaRouteSelector = MediaRouteSelector.Builder()
        .addControlCategory(CastMediaControlIntent.categoryForCast(CastConstants.RECEIVER_APP_ID))
        .build()

    private val routeCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = addCastRoute(route)
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) {
            castRoutes.remove(route.id)
            castRouteById.remove(route.id)
            rebuild()
        }

        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = addCastRoute(route)
    }

    private fun addCastRoute(route: MediaRouter.RouteInfo) {
        // Filtra apenas rotas do Google Cast (ignora a rota padrão do sistema).
        if (route.provider.packageName != "com.google.android.gms") return
        val device = DiscoveredDevice(
            id = "cast-${route.id}",
            name = route.name,
            host = "",
            port = 0,
            type = DeviceType.CAST
        )
        castRoutes[route.id] = device
        castRouteById[route.id] = route
        rebuild()
    }

    /** Rota MediaRouter correspondente a um dispositivo Cast (para select()). */
    fun routeFor(device: DiscoveredDevice): MediaRouter.RouteInfo? {
        val routeId = device.id.removePrefix("cast-")
        return castRouteById[routeId]
    }

    /**
     * Adiciona um receptor pelo `ip:porta` — necessário quando o mDNS/NSD não
     * atravessa o roteador (rede convidado, AP isolation, IPv6-only etc.).
     */
    fun addManualDevice(host: String, port: Int, name: String = "TV (IP manual)") {
        val cleanHost = host.trim().removePrefix("ws://").removePrefix("http://")
            .substringBefore('/').substringBefore(':')
        if (cleanHost.isEmpty()) return
        val device = DiscoveredDevice(
            id = "local-$cleanHost:$port",
            name = name,
            host = cleanHost,
            port = port,
            type = DeviceType.LOCAL
        )
        localServices[device.id] = device
        rebuild()
    }

    // ------------------------------------------------------------------- API

    fun start() {
        if (started) return
        started = true
        runCatching {
            nsdManager?.discoverServices(CastConstants.LOCAL_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }
        runCatching {
            mediaRouter.addCallback(
                castSelector,
                routeCallback,
                MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY
            )
        }
        mediaRouter.routes.forEach { addCastRoute(it) }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { nsdManager?.stopServiceDiscovery(discoveryListener) }
        runCatching { mediaRouter.removeCallback(routeCallback) }
        localServices.clear()
        castRoutes.clear()
        castRouteById.clear()
        rebuild()
    }

    private fun rebuild() {
        _devices.value = (localServices.values + castRoutes.values).sortedBy { it.name }
    }

    private companion object {
        const val NSD_RETRIES = 3
        const val NSD_RETRY_DELAY_MS = 1_500L
    }
}
