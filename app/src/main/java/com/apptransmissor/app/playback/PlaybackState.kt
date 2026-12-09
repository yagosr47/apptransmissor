package com.apptransmissor.app.playback

import com.apptransmissor.app.data.model.SubtitleTrack

/** Estado imutável exposto para a UI (celular e TV). */
data class PlaybackState(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val volume: Float = 1f,
    val title: String? = null,
    /** Mensagem de erro do player (ex.: fonte inacessível). `null` = sem erro. */
    val error: String? = null
)

/** Faixa de áudio disponível (da lista de Tracks do Media3). */
data class AudioOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?
)

/** Faixa de legenda disponível (da lista de Tracks do Media3). */
data class SubtitleOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?
)

/** Especificação de mídia passada ao player. */
data class MediaSpec(
    val url: String,
    val mimeType: String,
    val title: String? = null,
    val subtitles: List<SubtitleTrack> = emptyList()
)
