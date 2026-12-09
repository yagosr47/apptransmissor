package com.apptransmissor.app.data.model

/** Constantes de mimeType (espelham androidx.media3.common.MimeTypes). */
object MediaMime {
    const val HLS = "application/x-mpegURL"
    const val DASH = "application/dash+xml"
    const val MP4 = "video/mp4"
    const val VTT = "text/vtt"
    const val SRT = "application/x-subrip"

    /** mimeType de um arquivo pela extensão. */
    fun fromExtension(extension: String): String = when (extension.lowercase().trimStart('.')) {
        "m4v" -> MP4
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "ts" -> "video/mp2t"
        "avi" -> "video/x-msvideo"
        else -> MP4
    }
}

/** Uma fonte de vídeo reproduzível (HLS, DASH ou MP4). */
data class VideoSource(
    val url: String,
    val mimeType: String,
    val label: String
)

/** Legenda externa (.srt / .vtt) anexada ao MediaItem do Media3. */
data class SubtitleTrack(
    val url: String,
    val language: String,
    val label: String,
    val mimeType: String
)

/** Episódio de uma série. */
data class Episode(
    val id: String,
    val number: Int,
    val title: String,
    val description: String,
    val posterUrl: String?,
    val sources: List<VideoSource>,
    val subtitles: List<SubtitleTrack>,
    val durationMs: Long
)

/** Filme ou série. */
data class MediaItem(
    val id: String,
    val title: String,
    val description: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val genre: String,
    val year: Int,
    val rating: String,
    val sources: List<VideoSource>,
    val subtitles: List<SubtitleTrack>,
    val durationMs: Long,
    val episodes: List<Episode> = emptyList()
) {
    val isSeries: Boolean get() = episodes.isNotEmpty()
    fun primarySource(): VideoSource = sources.first()
}

/** Faixa horizontal do catálogo. */
data class MediaCategory(
    val id: String,
    val title: String,
    val items: List<MediaItem>,
    /** Texto auxiliar exibido no cabeçalho da faixa (ex.: "Demonstração"). */
    val subtitle: String? = null,
    /** Provedor que originou a faixa (para agrupar/identificar extensões). */
    val providerId: String? = null
)
