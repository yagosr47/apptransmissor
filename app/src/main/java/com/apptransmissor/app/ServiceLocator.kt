package com.apptransmissor.app

import android.app.Application
import android.content.Context
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.core.device.DevicePosture
import com.apptransmissor.app.core.device.DevicePostureDetector
import com.apptransmissor.app.core.util.NetworkUtils
import com.apptransmissor.app.data.repository.FavoritesRepository
import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.media.download.MediaDownloader
import com.apptransmissor.app.media.local.LocalMediaServer
import com.apptransmissor.app.transmit.CastConstants
import com.apptransmissor.app.transmit.DiscoveredDevice
import com.apptransmissor.app.transmit.Transmitter
import com.apptransmissor.app.transmit.server.TvReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Localizador de serviços simples (sem Hilt, para manter o APK enxuto).
 *
 * Na TV: sobe o receptor WebSocket + anúncio NSD.
 * No celular: sobe a descoberta de dispositivos (Cast + NSD) para transmissão.
 */
object ServiceLocator {

    lateinit var appContext: Context
        private set

    var posture: DevicePosture = DevicePosture.PHONE
        private set

    var tvReceiver: TvReceiver? = null
        private set

    var transmitter: Transmitter? = null
        private set

    /**
     * Servidor HTTP do celular: serve para a TV os vídeos baixados em
     * `filesDir/downloads` (usado em "Baixar e transmitir").
     */
    var localMediaServer: LocalMediaServer? = null
        private set

    fun initialize(app: Application) {
        appContext = app.applicationContext
        posture = DevicePostureDetector.detect(app)

        // Catálogo da Home (provedor embutido + extensões salvas).
        CatalogRepository.init(app)
        FavoritesRepository.init(app)

        if (posture == DevicePosture.TV) {
            tvReceiver = TvReceiver(app).also { it.start() }
        } else {
            transmitter = Transmitter(app).also { it.start() }
            localMediaServer = LocalMediaServer(
                File(app.filesDir, MediaDownloader.DIRECTORY),
                CastConstants.LOCAL_MEDIA_PORT
            ).also { it.start() }
        }
    }

    /**
     * URL do celular para um arquivo servido, ex.:
     * `http://192.168.0.12:8899/meu-video.mp4`.
     *
     * `null` se o IP local não for resolvido (celular no 4G, sem Wi-Fi) — assim a
     * TV não recebe um endereço que não alcança.
     */
    fun localMediaUrl(fileName: String): String? {
        val ip = NetworkUtils.localIpAddress(appContext) ?: return null
        val server = localMediaServer ?: return null
        if (!server.isRunning) server.start()
        val port = server.boundPort
        return "http://$ip:$port/${encodePathSegment(fileName)}"
    }

    /** Codifica um nome de arquivo para caminho de URL (espaços, acentos etc.). */
    private fun encodePathSegment(name: String): String = buildString {
        for (ch in name) {
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in ".-_~") {
                append(ch)
            } else {
                for (b in ch.toString().toByteArray(StandardCharsets.UTF_8)) {
                    append('%').append(String.format(java.util.Locale.US, "%02X", b.toInt() and 0xFF))
                }
            }
        }
    }

    /**
     * Testa em loopback se o servidor local está conseguindo servir [fileName].
     * Usado antes de transmitir, para não enviar à TV um endereço que não responde.
     */
    suspend fun probeLocalMedia(fileName: String): Boolean {
        val server = localMediaServer ?: return false
        if (!server.isRunning) server.start()
        return withContext(Dispatchers.IO) {
            runCatching {
                val name = encodePathSegment(fileName)
                val conn = URL("http://127.0.0.1:${server.boundPort}/$name")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 3_000
                conn.readTimeout = 3_000
                conn.requestMethod = "HEAD"
                conn.responseCode == 200
            }.getOrDefault(false)
        }
    }

    // Sessão remota atual (para o celular controlar a TV).
    var remoteItem: MediaItem? = null
    var remoteEpisode: Episode? = null
    var remoteDevice: DiscoveredDevice? = null

    fun shutdown() {
        tvReceiver?.stop()
        tvReceiver = null
        transmitter?.stop()
        transmitter = null
        localMediaServer?.stop()
        localMediaServer = null
    }
}
