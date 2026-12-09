package com.apptransmissor.app.transmit.protocol

import org.json.JSONObject

/**
 * Pedido de transmissão.
 *
 * REGRA DE QUALIDADE: o celular envia APENAS a URL direta do vídeo, o tempo exato
 * de reprodução, o idioma do áudio e a legenda selecionada. Nunca é feito
 * espelhamento de tela — a TV baixa o vídeo direto da fonte, na maior resolução.
 */
data class PlayRequest(
    val url: String,
    val mimeType: String,
    val title: String?,
    val positionMs: Long,
    val audioLanguage: String?,
    val subtitleLanguage: String?,
    val qualityHeight: Int?
)

/** Comandos que o celular envia para a TV (controle remoto). */
sealed interface RemoteCommand {
    data class Play(
        val url: String,
        val mimeType: String,
        val title: String?,
        val positionMs: Long,
        val audioLanguage: String?,
        val subtitleLanguage: String?,
        val qualityHeight: Int?
    ) : RemoteCommand

    data class Pause(val positionMs: Long) : RemoteCommand
    data class Resume(val positionMs: Long) : RemoteCommand
    data class Seek(val positionMs: Long) : RemoteCommand
    data class SetVolume(val volume: Float) : RemoteCommand
    data class SetQuality(val height: Int?) : RemoteCommand
    data class SetAudio(val language: String?) : RemoteCommand
    data class SetSubtitle(val language: String?) : RemoteCommand
    data class Next(val url: String?, val mimeType: String?, val title: String?) : RemoteCommand
    data object Stop : RemoteCommand
}

/** Eventos que a TV envia para o celular. */
sealed interface RemoteEvent {
    data class State(
        val positionMs: Long,
        val durationMs: Long,
        val bufferedMs: Long,
        val isPlaying: Boolean,
        val volume: Float,
        val title: String?
    ) : RemoteEvent

    data class Ended(val nextUrl: String?, val nextMimeType: String?, val nextTitle: String?) : RemoteEvent
    data class Error(val message: String) : RemoteEvent
}

/** Codificador/decodificador JSON do protocolo. */
object MessageCodec {

    fun encodeCommand(command: RemoteCommand): String {
        val json = JSONObject()
        when (command) {
            is RemoteCommand.Play -> json.apply {
                put("type", "play")
                put("url", command.url)
                put("mimeType", command.mimeType)
                put("title", command.title ?: JSONObject.NULL)
                put("positionMs", command.positionMs)
                put("audioLanguage", command.audioLanguage ?: JSONObject.NULL)
                put("subtitleLanguage", command.subtitleLanguage ?: JSONObject.NULL)
                put("qualityHeight", command.qualityHeight ?: JSONObject.NULL)
            }
            is RemoteCommand.Pause -> json.apply {
                put("type", "pause"); put("positionMs", command.positionMs)
            }
            is RemoteCommand.Resume -> json.apply {
                put("type", "resume"); put("positionMs", command.positionMs)
            }
            is RemoteCommand.Seek -> json.apply {
                put("type", "seek"); put("positionMs", command.positionMs)
            }
            is RemoteCommand.SetVolume -> json.apply {
                put("type", "volume"); put("volume", command.volume.toDouble())
            }
            is RemoteCommand.SetQuality -> json.apply {
                put("type", "quality"); put("height", command.height ?: JSONObject.NULL)
            }
            is RemoteCommand.SetAudio -> json.apply {
                put("type", "audio"); put("language", command.language ?: JSONObject.NULL)
            }
            is RemoteCommand.SetSubtitle -> json.apply {
                put("type", "subtitle"); put("language", command.language ?: JSONObject.NULL)
            }
            is RemoteCommand.Next -> json.apply {
                put("type", "next")
                put("url", command.url ?: JSONObject.NULL)
                put("mimeType", command.mimeType ?: JSONObject.NULL)
                put("title", command.title ?: JSONObject.NULL)
            }
            is RemoteCommand.Stop -> json.apply { put("type", "stop") }
        }
        return json.toString()
    }

    fun decodeCommand(text: String): RemoteCommand? = runCatching {
        val json = JSONObject(text)
        when (json.optString("type")) {
            "play" -> RemoteCommand.Play(
                url = json.getString("url"),
                mimeType = json.optString("mimeType", "video/mp4"),
                title = json.optStringOrNull("title"),
                positionMs = json.optLong("positionMs", 0L),
                audioLanguage = json.optStringOrNull("audioLanguage"),
                subtitleLanguage = json.optStringOrNull("subtitleLanguage"),
                qualityHeight = if (json.isNull("qualityHeight")) null else json.optInt("qualityHeight")
            )
            "pause" -> RemoteCommand.Pause(json.optLong("positionMs", 0L))
            "resume" -> RemoteCommand.Resume(json.optLong("positionMs", 0L))
            "seek" -> RemoteCommand.Seek(json.optLong("positionMs", 0L))
            "volume" -> RemoteCommand.SetVolume(json.optDouble("volume", 1.0).toFloat())
            "quality" -> RemoteCommand.SetQuality(
                if (json.isNull("height")) null else json.optInt("height")
            )
            "audio" -> RemoteCommand.SetAudio(json.optStringOrNull("language"))
            "subtitle" -> RemoteCommand.SetSubtitle(json.optStringOrNull("language"))
            "next" -> RemoteCommand.Next(
                url = json.optStringOrNull("url"),
                mimeType = json.optStringOrNull("mimeType"),
                title = json.optStringOrNull("title")
            )
            "stop" -> RemoteCommand.Stop
            else -> null
        }
    }.getOrNull()

    fun encodeEvent(event: RemoteEvent): String {
        val json = JSONObject()
        when (event) {
            is RemoteEvent.State -> json.apply {
                put("type", "state")
                put("positionMs", event.positionMs)
                put("durationMs", event.durationMs)
                put("bufferedMs", event.bufferedMs)
                put("isPlaying", event.isPlaying)
                put("volume", event.volume.toDouble())
                put("title", event.title ?: JSONObject.NULL)
            }
            is RemoteEvent.Ended -> json.apply {
                put("type", "ended")
                put("nextUrl", event.nextUrl ?: JSONObject.NULL)
                put("nextMimeType", event.nextMimeType ?: JSONObject.NULL)
                put("nextTitle", event.nextTitle ?: JSONObject.NULL)
            }
            is RemoteEvent.Error -> json.apply {
                put("type", "error"); put("message", event.message)
            }
        }
        return json.toString()
    }

    fun decodeEvent(text: String): RemoteEvent? = runCatching {
        val json = JSONObject(text)
        when (json.optString("type")) {
            "state" -> RemoteEvent.State(
                positionMs = json.optLong("positionMs", 0L),
                durationMs = json.optLong("durationMs", 0L),
                bufferedMs = json.optLong("bufferedMs", 0L),
                isPlaying = json.optBoolean("isPlaying", false),
                volume = json.optDouble("volume", 1.0).toFloat(),
                title = json.optStringOrNull("title")
            )
            "ended" -> RemoteEvent.Ended(
                nextUrl = json.optStringOrNull("nextUrl"),
                nextMimeType = json.optStringOrNull("nextMimeType"),
                nextTitle = json.optStringOrNull("nextTitle")
            )
            "error" -> RemoteEvent.Error(json.optString("message", "Erro na TV"))
            else -> null
        }
    }.getOrNull()

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key, null)
}
