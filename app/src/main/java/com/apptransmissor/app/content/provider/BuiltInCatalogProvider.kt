package com.apptransmissor.app.content.provider

import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.data.model.SubtitleTrack
import com.apptransmissor.app.data.model.VideoSource

/**
 * Provedor embutido (conteúdo de demonstração).
 *
 * As URLs são fluxos públicos de teste (HLS/DASH/MP4) e as legendas são assets
 * locais (`asset:///subtitles/...`). Organizado nas quatro categorias da Home:
 * Filmes, Séries, Animes e Doramas.
 *
 * As faixas de Animes/Doramas usam os mesmos fluxos de teste, só para demonstrar
 * o layout — para catálogos reais, ative uma extensão na aba **Extensões**.
 */
object BuiltInCatalogProvider : ContentProvider {

    override val id: String = "builtin"
    override val name: String = "Demonstração"

    private val subsPt = SubtitleTrack(
        url = "asset:///subtitles/bbb_pt.vtt",
        language = "pt-BR",
        label = "Português",
        mimeType = MediaMime.VTT
    )
    private val subsEn = SubtitleTrack(
        url = "asset:///subtitles/bbb_en.vtt",
        language = "en",
        label = "English",
        mimeType = MediaMime.VTT
    )
    private val subsEs = SubtitleTrack(
        url = "asset:///subtitles/bbb_pt.vtt",
        language = "es",
        label = "Español",
        mimeType = MediaMime.VTT
    )

    private fun poster(id: String) = "https://picsum.photos/seed/$id/400/600"
    private fun backdrop(id: String) = "https://picsum.photos/seed/${id}bg/1280/720"

    private val bigBuckBunnyHls = VideoSource(
        url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
        mimeType = MediaMime.HLS,
        label = "HLS"
    )
    private val bigBuckBunnyDash = VideoSource(
        url = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps.mpd",
        mimeType = MediaMime.DASH,
        label = "DASH"
    )
    private val bigBuckBunny4k = VideoSource(
        url = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps_4k.mpd",
        mimeType = MediaMime.DASH,
        label = "DASH 4K"
    )
    private val sintelDash = VideoSource(
        url = "https://bitdash-a.akamaihd.net/content/sintel/sintel.mpd",
        mimeType = MediaMime.DASH,
        label = "DASH"
    )
    private val tearsOfSteelHls = VideoSource(
        url = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
        mimeType = MediaMime.HLS,
        label = "HLS"
    )
    private val mp4Sample = VideoSource(
        url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
        mimeType = MediaMime.MP4,
        label = "MP4"
    )

    private fun movie(
        id: String,
        title: String,
        description: String,
        genre: String,
        year: Int,
        rating: String,
        source: VideoSource,
        subtitles: List<SubtitleTrack> = listOf(subsPt, subsEn),
        durationMs: Long = 15 * 60_000L
    ) = MediaItem(
        id = id,
        title = title,
        description = description,
        posterUrl = poster(id),
        backdropUrl = backdrop(id),
        genre = genre,
        year = year,
        rating = rating,
        sources = listOf(source),
        subtitles = subtitles,
        durationMs = durationMs
    )

    private fun episode(
        id: String,
        number: Int,
        title: String,
        source: VideoSource,
        durationMs: Long = 24 * 60_000L
    ) = Episode(
        id = id,
        number = number,
        title = title,
        description = "Episódio $number — $title.",
        posterUrl = poster(id),
        sources = listOf(source),
        subtitles = listOf(subsPt, subsEn, subsEs),
        durationMs = durationMs
    )

    private val series = MediaItem(
        id = "serie-tec",
        title = "TEC ao Quadrado",
        description = "Uma série de ficção sobre tecnologia, streaming e TVs conectadas.",
        posterUrl = poster("serie-tec"),
        backdropUrl = backdrop("serie-tec"),
        genre = "Ficção",
        year = 2025,
        rating = "14",
        sources = emptyList(),
        subtitles = emptyList(),
        durationMs = 0,
        episodes = listOf(
            episode("serie-tec-e1", 1, "O Sinal", bigBuckBunnyHls, 24 * 60_000L),
            episode("serie-tec-e2", 2, "A Rede", bigBuckBunnyDash, 24 * 60_000L),
            episode("serie-tec-e3", 3, "Em 4K", bigBuckBunny4k, 24 * 60_000L)
        )
    )

    private val movies = listOf(
        movie(
            id = "bbb-hls",
            title = "Big Buck Bunny (HLS)",
            description = "Coelho gigante, floresta e muita confusão. Fluxo HLS adaptativo.",
            genre = "Animação",
            year = 2008,
            rating = "L",
            source = bigBuckBunnyHls
        ),
        movie(
            id = "bbb-dash",
            title = "Big Buck Bunny (DASH)",
            description = "O mesmo clássico em DASH, com múltiplas faixas de bitrate.",
            genre = "Animação",
            year = 2008,
            rating = "L",
            source = bigBuckBunnyDash
        ),
        movie(
            id = "bbb-4k",
            title = "Big Buck Bunny (4K)",
            description = "Demonstração 4K (2160p) via DASH. Exige rede robusta.",
            genre = "Animação",
            year = 2008,
            rating = "L",
            source = bigBuckBunny4k,
            durationMs = 10 * 60_000L
        ),
        movie(
            id = "sintel",
            title = "Sintel (DASH)",
            description = "Curta da Blender Foundation em DASH.",
            genre = "Fantasia",
            year = 2010,
            rating = "12",
            source = sintelDash
        ),
        movie(
            id = "tears",
            title = "Tears of Steel (HLS)",
            description = "Curta de ação com efeitos visuais, em HLS.",
            genre = "Ficção",
            year = 2012,
            rating = "12",
            source = tearsOfSteelHls
        ),
        movie(
            id = "bbb-mp4",
            title = "Big Buck Bunny (MP4)",
            description = "MP4 progressivo, ideal para testar o seletor de qualidade.",
            genre = "Animação",
            year = 2008,
            rating = "L",
            source = mp4Sample
        )
    )

    // As faixas abaixo usam fluxos de teste apenas para demonstrar o layout.
    // Conteúdo real de animes/doramas entra pelas extensões (aba Extensões).
    private val animes = listOf(
        movie(
            id = "anime-demo-1",
            title = "Anime — Demo 1",
            description = "Item de demonstração da faixa Animes. Ative uma extensão para ver catálogos reais.",
            genre = "Animação",
            year = 2024,
            rating = "12",
            source = bigBuckBunnyHls
        ),
        movie(
            id = "anime-demo-2",
            title = "Anime — Demo 2",
            description = "Item de demonstração da faixa Animes. Ative uma extensão para ver catálogos reais.",
            genre = "Ação",
            year = 2024,
            rating = "14",
            source = tearsOfSteelHls
        ),
        movie(
            id = "anime-demo-3",
            title = "Anime — Demo 3",
            description = "Item de demonstração da faixa Animes. Ative uma extensão para ver catálogos reais.",
            genre = "Fantasia",
            year = 2023,
            rating = "12",
            source = sintelDash
        )
    )

    private val doramas = listOf(
        movie(
            id = "dorama-demo-1",
            title = "Dorama — Demo 1",
            description = "Item de demonstração da faixa Doramas. Ative uma extensão para ver catálogos reais.",
            genre = "Drama",
            year = 2024,
            rating = "14",
            source = bigBuckBunnyDash
        ),
        movie(
            id = "dorama-demo-2",
            title = "Dorama — Demo 2",
            description = "Item de demonstração da faixa Doramas. Ative uma extensão para ver catálogos reais.",
            genre = "Romance",
            year = 2023,
            rating = "12",
            source = mp4Sample
        )
    )

    private val demoNote =
        "Demonstração — use a aba Extensões para ativar catálogos reais"

    override suspend fun categories(): List<MediaCategory> = buildCategories()

    /** Versão síncrona (dados embutidos) para fachadas e testes. */
    fun categoriesSync(): List<MediaCategory> = buildCategories()

    override suspend fun allItems(): List<MediaItem> = buildCategories().flatMap { it.items }

    /** Versão síncrona (dados embutidos) para fachadas e testes. */
    fun allItemsSync(): List<MediaItem> = buildCategories().flatMap { it.items }

    fun findById(itemId: String): MediaItem? =
        allItemsSync().firstOrNull { it.id == itemId }

    fun nextEpisode(item: MediaItem, currentEpisodeId: String?): Episode? {
        if (!item.isSeries) return null
        val index = item.episodes.indexOfFirst { it.id == currentEpisodeId }
        return if (index in 0 until item.episodes.size - 1) item.episodes[index + 1] else null
    }

    private fun buildCategories(): List<MediaCategory> = listOf(
        MediaCategory("cat-filmes", "Filmes", movies, providerId = id),
        MediaCategory("cat-series", "Séries", listOf(series), providerId = id),
        MediaCategory("cat-animes", "Animes", animes, demoNote, id),
        MediaCategory("cat-doramas", "Doramas", doramas, demoNote, id)
    )
}
