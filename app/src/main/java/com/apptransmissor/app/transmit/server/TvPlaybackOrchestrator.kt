package com.apptransmissor.app.transmit.server

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.playback.ExoPlayerPlaybackController
import com.apptransmissor.app.playback.MediaSpec
import com.apptransmissor.app.playback.PlaybackState
import com.apptransmissor.app.playback.VideoQuality
import com.apptransmissor.app.transmit.protocol.RemoteCommand
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Orquestra o player da TV a partir dos comandos recebidos do celular.
 * A TV sempre reproduz na maior resolução disponível da fonte (1080p/4K).
 */
class TvPlaybackOrchestrator(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    val controller = ExoPlayerPlaybackController(context.applicationContext)

    val state: StateFlow<PlaybackState> get() = controller.state

    private val _playRequested = MutableSharedFlow<String>(extraBufferCapacity = 1)
    /** Emitido quando o celular pede uma nova reprodução (para abrir o player na TV). */
    val playRequested: SharedFlow<String> get() = _playRequested

    /**
     * Os comandos chegam pela thread do WebSocket (Java-WebSocket), mas o ExoPlayer
     * só aceita chamadas na **thread principal** — o Looper em que ele foi criado.
     * Sem esse despacho, `play()` lança "Player is accessed on the wrong thread", a
     * reprodução nunca começa e a TV fica com a tela preta e o tempo "0 / 0".
     */
    fun handle(command: RemoteCommand) {
        mainHandler.post { apply(command) }
    }

    private fun apply(command: RemoteCommand) {
        when (command) {
            is RemoteCommand.Play -> {
                _playRequested.tryEmit(command.title ?: "Reprodução remota")
                val spec = MediaSpec(
                    url = command.url,
                    mimeType = command.mimeType,
                    title = command.title
                )
                controller.play(spec, command.positionMs)
                controller.setAudioLanguage(command.audioLanguage)
                controller.setSubtitleLanguage(command.subtitleLanguage)
                controller.setQuality(
                    if (command.qualityHeight != null) VideoQuality.fromHeight(command.qualityHeight)
                    else VideoQuality.AUTO
                )
            }

            is RemoteCommand.Pause -> controller.pause()
            is RemoteCommand.Resume -> controller.play()
            is RemoteCommand.Seek -> controller.seekTo(command.positionMs)
            is RemoteCommand.SetVolume -> controller.setVolume(command.volume)
            is RemoteCommand.SetQuality ->
                controller.setQuality(VideoQuality.fromHeight(command.height))

            is RemoteCommand.SetAudio -> controller.setAudioLanguage(command.language)
            is RemoteCommand.SetSubtitle -> controller.setSubtitleLanguage(command.language)

            is RemoteCommand.Next -> {
                val url = command.url
                if (!url.isNullOrBlank()) {
                    controller.play(
                        MediaSpec(
                            url = url,
                            mimeType = command.mimeType ?: MediaMime.MP4,
                            title = command.title
                        ),
                        positionMs = 0L
                    )
                }
            }

            is RemoteCommand.Stop -> controller.stop()
        }
    }

    fun release() = controller.release()
}
