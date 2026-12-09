package com.apptransmissor.app.cast

import android.content.Context
import com.apptransmissor.app.transmit.PlayRequest
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import org.json.JSONObject

/**
 * Transporte via Google Cast.
 *
 * Envia a URL direta do vídeo para o receiver da TV, junto com o timestamp e os
 * idiomas no customData. O receiver (Default Media Receiver ou um receiver web
 * customizado) faz o download direto da fonte — nada de espelhamento de tela.
 */
class CastTransport(context: Context) {

    private val castContext: CastContext? = runCatching {
        CastContext.getSharedInstance(context.applicationContext)
    }.getOrNull()

    fun currentSession(): CastSession? =
        castContext?.sessionManager?.currentCastSession?.takeIf { it.isConnected }

    fun load(request: PlayRequest): Result<Unit> {
        val session = currentSession()
            ?: return Result.failure(IllegalStateException("Conecte-se a uma TV pelo botão Cast"))

        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            request.title?.let { putString(MediaMetadata.KEY_TITLE, it) }
        }

        val mediaInfo = MediaInfo.Builder(request.url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(request.mimeType)
            .setMetadata(metadata)
            .build()

        val customData = JSONObject().apply {
            put("positionMs", request.positionMs)
            put("audioLanguage", request.audioLanguage ?: JSONObject.NULL)
            put("subtitleLanguage", request.subtitleLanguage ?: JSONObject.NULL)
            put("qualityHeight", request.qualityHeight ?: JSONObject.NULL)
        }

        val loadRequest = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(true)
            .setCurrentTime(request.positionMs)
            .setCustomData(customData)
            .build()

        session.remoteMediaClient?.load(loadRequest)
        return Result.success(Unit)
    }

    fun play() { currentSession()?.remoteMediaClient?.play() }
    fun pause() { currentSession()?.remoteMediaClient?.pause() }
    fun seekTo(positionMs: Long) { currentSession()?.remoteMediaClient?.seek(positionMs) }

    /** Volume do próprio dispositivo Cast (0.0 a 1.0), como o controle remoto da TV. */
    fun setVolume(volume: Double) { currentSession()?.setVolume(volume) }
}
