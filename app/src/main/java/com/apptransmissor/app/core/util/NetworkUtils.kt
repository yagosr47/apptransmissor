package com.apptransmissor.app.core.util

import android.content.Context
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

/**
 * Utilidades de rede local.
 *
 * O celular precisa saber o próprio IPv4 para servir os vídeos baixados à TV
 * (`http://<ip-do-celular>:8899/…`). A TV só consegue baixar se o endereço for o
 * da rede local (Wi-Fi) — se o celular estiver no 4G, o IP não é alcançável.
 */
object NetworkUtils {

    /** IPv4 do aparelho na rede local (Wi-Fi) ou `null` se não for possível resolver. */
    fun localIpAddress(context: Context): String? {
        wifiIpAddress(context)?.let { return it }
        return interfaceIpAddress()
    }

    private fun wifiIpAddress(context: Context): String? = runCatching {
        val wifi = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        @Suppress("DEPRECATION")
        val ip = wifi.connectionInfo?.ipAddress ?: 0
        if (ip == 0) return null
        String.format(
            Locale.US,
            "%d.%d.%d.%d",
            ip and 0xff,
            (ip shr 8) and 0xff,
            (ip shr 16) and 0xff,
            (ip shr 24) and 0xff
        )
    }.getOrNull()

    /**
     * Fall back: a primeira interface de rede local com IPv4 site-local.
     *
     * Evita interfaces de dados móveis (rmnet/ccmni), USB/tether, VPN e P2P —
     * endereços desses tipos não são alcançáveis pela TV.
     */
    private fun interfaceIpAddress(): String? = runCatching {
        val up = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
        val local = up.filter { it.name.startsWith("wlan") || it.name.startsWith("eth") || it.name.startsWith("ap") }
        val pool = local.ifEmpty {
            up.filterNot {
                it.name.startsWith("rmnet") ||
                    it.name.startsWith("ccmni") ||
                    it.name.startsWith("usb") ||
                    it.name.startsWith("rndis") ||
                    it.name.startsWith("tun") ||
                    it.name.startsWith("dummy") ||
                    it.name.startsWith("p2p")
            }
        }
        pool.flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()
}
