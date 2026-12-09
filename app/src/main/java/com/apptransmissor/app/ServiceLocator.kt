package com.apptransmissor.app

import android.app.Application
import android.content.Context
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.core.device.DevicePosture
import com.apptransmissor.app.core.device.DevicePostureDetector
import com.apptransmissor.app.data.repository.FavoritesRepository
import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.transmit.DiscoveredDevice
import com.apptransmissor.app.transmit.Transmitter
import com.apptransmissor.app.transmit.server.TvReceiver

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
    }
}
