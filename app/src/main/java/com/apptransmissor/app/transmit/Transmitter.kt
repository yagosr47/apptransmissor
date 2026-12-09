package com.apptransmissor.app.transmit

import android.content.Context
import com.apptransmissor.app.cast.CastTransport
import com.apptransmissor.app.transmit.client.LocalRemoteClient
import com.apptransmissor.app.transmit.protocol.RemoteCommand
import com.apptransmissor.app.transmit.protocol.RemoteEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import java.net.URI

/**
 * Fachada de transmissão do celular.
 *
 * Regra de qualidade: apenas URL direta, timestamp, idioma de áudio e legenda.
 * Nenhuma imagem de tela é enviada — a TV baixa o vídeo da fonte em 1080p/4K.
 */
class Transmitter(context: Context) {

    private val appContext = context.applicationContext
    val discovery = DeviceDiscovery(appContext)
    private val castTransport = CastTransport(appContext)

    val devices: StateFlow<List<DiscoveredDevice>> get() = discovery.devices

    fun start() = discovery.start()
    fun stop() = discovery.stop()

    /** Envia o pedido para o dispositivo escolhido. */
    suspend fun send(device: DiscoveredDevice, request: PlayRequest): Result<Unit> =
        withContext(Dispatchers.IO) {
            when (device.type) {
                DeviceType.CAST -> castTransport.load(request)
                DeviceType.LOCAL -> sendViaWebSocket(device, request)
            }
        }

    /** Seleciona a rota do Chromecast para iniciar a sessão Cast. */
    fun selectCastRoute(device: DiscoveredDevice) {
        discovery.routeFor(device)?.select()
    }

    /** Conexão persistente para o modo controle remoto. */
    fun connectRemote(device: DiscoveredDevice, onEvent: (RemoteEvent) -> Unit): LocalRemoteClient {
        val client = LocalRemoteClient(URI("ws://${device.host}:${device.port}"))
        client.onEvent = onEvent
        client.connect()
        return client
    }

    private suspend fun sendViaWebSocket(
        device: DiscoveredDevice,
        request: PlayRequest
    ): Result<Unit> = suspendCancellableCoroutine { cont ->
        val client = LocalRemoteClient(URI("ws://${device.host}:${device.port}"))
        client.onOpen = {
            client.sendCommand(
                RemoteCommand.Play(
                    url = request.url,
                    mimeType = request.mimeType,
                    title = request.title,
                    positionMs = request.positionMs,
                    audioLanguage = request.audioLanguage,
                    subtitleLanguage = request.subtitleLanguage,
                    qualityHeight = request.qualityHeight
                )
            )
            if (cont.isActive) cont.resume(Result.success(Unit))
        }
        client.onEvent = { event ->
            if (event is RemoteEvent.Error && cont.isActive) {
                cont.resume(Result.failure(IllegalStateException(event.message)))
            }
        }
        client.onErrorEvent = { error ->
            if (cont.isActive) cont.resume(Result.failure(error))
        }
        runCatching { client.connect() }.onFailure { error ->
            if (cont.isActive) cont.resume(Result.failure(error))
        }
        cont.invokeOnCancellation { runCatching { client.close() } }
    }
}
