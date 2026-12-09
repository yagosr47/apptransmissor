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
import java.io.File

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
     * URL do celular para um arquivo baixado, ex.:
     * `http://192.168.0.12:8899/meu-video.mp4`. `null` se o IP não for resolvido.
     */
    fun localMediaUrl(fileName: String): String? {
        val ip = NetworkUtils.localIpAddress(appContext) ?: return null
        val port = localMediaServer?.boundPort ?: CastConstants.LOCAL_MEDIA_PORT
        return "http://$ip:$port/$fileName"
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
