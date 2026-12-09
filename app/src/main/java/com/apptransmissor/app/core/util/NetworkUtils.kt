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
 * (`http://<ip-do-celular>:8899/…`).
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

    /** Fall back: primeira interface ativa com IPv4 site-local (ex.: 192.168.x.x). */
    private fun interfaceIpAddress(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()
}
