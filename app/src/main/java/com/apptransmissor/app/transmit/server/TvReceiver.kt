package com.apptransmissor.app.transmit.server

import android.content.Context
import com.apptransmissor.app.playback.PlaybackState
import com.apptransmissor.app.transmit.CastConstants
import com.apptransmissor.app.transmit.protocol.MessageCodec
import com.apptransmissor.app.transmit.protocol.RemoteEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Receptor completo que roda na TV:
 *  - WebSocket server (ws://0.0.0.0:8888) para receber o URL/timestamp/idiomas;
 *  - anúncio NSD para o celular descobrir a TV na rede;
 *  - broadcast do estado de reprodução de volta para o celular (controle sincronizado).
 */
class TvReceiver(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val orchestrator = TvPlaybackOrchestrator(context.applicationContext)

    private val server = LocalWebSocketServer(CastConstants.LOCAL_PORT) { raw ->
        runCatching {
            MessageCodec.decodeCommand(raw)?.let { orchestrator.handle(it) }
        }.onFailure {
            android.util.Log.w("TvReceiver", "Falha ao processar comando: ${it.message}")
        }
    }

    private val advertiser = TvAdvertiser(
        context = context.applicationContext,
        port = CastConstants.LOCAL_PORT,
        serviceName = "AppTransmissor TV"
    )

    private var broadcastJob: Job? = null

    val state: StateFlow<PlaybackState> get() = orchestrator.state

    val playRequested get() = orchestrator.playRequested

    fun start() {
        runCatching { server.start() }.onFailure {
            android.util.Log.w("TvReceiver", "Falha ao subir receptor WebSocket: ${it.message}")
        }
        advertiser.start()
        broadcastJob?.cancel()
        broadcastJob = scope.launch {
            orchestrator.state.collect { st ->
                server.broadcast(
                    MessageCodec.encodeEvent(
                        RemoteEvent.State(
                            positionMs = st.positionMs,
                            durationMs = st.durationMs,
                            bufferedMs = st.bufferedMs,
                            isPlaying = st.isPlaying,
                            volume = st.volume,
                            title = st.title
                        )
                    )
                )
            }
        }
    }

    fun stop() {
        broadcastJob?.cancel()
        runCatching { server.stop(1000) }
        advertiser.stop()
        orchestrator.release()
    }
}
