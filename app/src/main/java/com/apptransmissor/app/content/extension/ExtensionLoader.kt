package com.apptransmissor.app.content.extension

import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.data.model.SubtitleTrack
import com.apptransmissor.app.data.model.VideoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Baixa e converte um manifesto/catálogo externo (JSON) em dados do app.
 *
 * A URL colada pelo usuário é usada **exatamente como está** (nada de acrescentar
 * `/catalog.json` ou `/manifest.json`) e pode apontar para:
 *  - um **manifesto** com `catalogUrl` (o catálogo fica em outro endereço, relativo ou
 *    absoluto);
 *  - um **manifesto** com as `categories` embutidas;
 *  - um **catálogo direto** (`{ "categories": [...] }` ou `{ "items": [...] }`);
 *  - um **manifesto Stremio** (`manifest.json`), detectado por `catalogs`; as faixas são
 *    montadas buscando `catalog/{tipo}/{id}.json` na mesma origem.
 *
 *  > Os metas do Stremio trazem capa/título/ano, mas **não** trazem fontes de vídeo.
 *  > Addons como Cinemeta e anime-kitsu são catálogos de metadados.
 *
 * Esquema de um item (filme ou episódio de série):
 * ```
 * {
 *   "id": "x", "title": "...", "description": "...",
 *   "posterUrl": "...", "backdropUrl": "...",
 *   "genre": "...", "year": 2024, "rating": "12",
 *   "isSeries": false,
 *   "sources": [ { "url": "https://.../video.m3u8", "mimeType": "application/x-mpegURL", "label": "1080p" } ],
 *   "subtitles": [ { "url": "...", "language": "pt-BR", "label": "Português", "mimeType": "text/vtt" } ],
 *   "durationMs": 5400000,
 *   "episodes": [ { "id": "e1", "number": 1, "title": "...", "sources": [...], ... } ]
 * }
 * ```
 */
object ExtensionLoader {

    data class RemoteCatalog(
        val manifest: ExtensionManifest,
        val categories: List<MediaCategory>
    )

    /** Baixa o manifesto (sem o catálogo) para cadastrar a extensão. */
    suspend fun fetchManifest(url: String): ExtensionManifest = withContext(Dispatchers.IO) {
        val normalized = normalizeUrl(url)
        parseManifest(fetch(normalized), normalized)
    }

    /** Interpreta um corpo JSON de catálogo (também usado em testes). */
    fun parseCatalogBody(body: String, posterBase: String): List<MediaCategory> =
        parseCategories(JSONObject(body), posterBase)

    /** Baixa o manifesto e o catálogo, devolvendo as faixas prontas. */
    suspend fun load(info: ExtensionInfo): RemoteCatalog = withContext(Dispatchers.IO) {
        val url = normalizeUrl(info.url)
        val body = fetch(url)
        val manifest = parseManifest(body, url)
        val catalogUrlRaw = manifest.catalogUrl
        val categories = when {
            // Padrão Stremio: cada `catalogs[]` vira uma faixa.
            manifest.isStremio -> loadStremioCatalogs(url, manifest)
            // Manifesto com o catálogo em outro endereço (aceita caminho relativo).
            catalogUrlRaw != null -> {
                val catalogUrl = resolve(catalogUrlRaw, url) ?: catalogUrlRaw
                parseCategories(JSONObject(fetch(catalogUrl)), manifest.posterBase)
            }
            else -> parseCategories(JSONObject(body), manifest.posterBase)
        }
        RemoteCatalog(manifest = manifest, categories = categories)
    }

    // ------------------------------------------------------------------ rede

    /**
     * Devolve a URL **exatamente** como colada pelo usuário — o app nunca acrescenta
     * caminhos (`/catalog.json`, `/manifest.json`, ...). Só corrige:
     *  - espaços/quebras nas bordas;
     *  - página do GitHub (`/blob/…`, `/tree/…`, `/raw/…`) convertida para o arquivo
     *    cru em `raw.githubusercontent.com` (página HTML do GitHub não é JSON e o
     *    servidor responde 404/HTML).
     */
    fun normalizeUrl(raw: String): String {
        val url = raw.trim().replace("\n", "").replace("\r", "")
        val github = Regex("^https?://github\\.com/([^/]+)/([^/]+)/(?:blob|tree|raw)/([^/]+)/(.+)$")
        github.find(url)?.let { match ->
            val (user, repo, branch, path) = match.destructured
            return "https://raw.githubusercontent.com/$user/$repo/$branch/${path.substringBefore('#')}"
        }
        return url
    }

    private fun fetch(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AppTransmissor-Extension/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code ao buscar o catálogo")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    // ---------------------------------------------------------------- parsing

    fun parseManifest(body: String, url: String): ExtensionManifest {
        val root = JSONObject(body)
        val fallbackId = deriveId(url)

        // O padrão Stremio (`manifest.json`) declara `catalogs` e `resources`.
        val stremioCatalogsArr = root.optJSONArray("catalogs")
        val isStremio = stremioCatalogsArr != null
        val stremioCatalogs = if (isStremio) {
            (0 until stremioCatalogsArr.length()).mapNotNull { idx ->
                val cat = stremioCatalogsArr.optJSONObject(idx) ?: return@mapNotNull null
                StremioCatalogDto(
                    type = cat.stringOr("type").ifEmpty { "movie" },
                    id = cat.stringOr("id").ifEmpty { "catalog$idx" },
                    name = cat.stringOr("name").ifEmpty { cat.stringOr("id") }
                )
            }
        } else {
            emptyList()
        }
        val typesArr = root.optJSONArray("types")

        return ExtensionManifest(
            id = root.stringOr("id").ifEmpty { fallbackId },
            name = root.stringOr("name").ifEmpty { fallbackId },
            description = root.stringOr("description"),
            version = root.stringOr("version"),
            author = root.stringOr("author"),
            catalogUrl = root.stringOr("catalogUrl").ifEmpty { null },
            posterBase = root.stringOr("posterBase"),
            isStremio = isStremio,
            stremioCatalogs = stremioCatalogs,
            stremioTypes = typesArr?.let { arr ->
                (0 until arr.length()).mapNotNull { idx ->
                    arr.optString(idx, "").ifEmpty { null }
                }
            } ?: emptyList()
        )
    }

    /**
     * Monta as faixas de um manifesto Stremio buscando `catalog/{tipo}/{id}.json`.
     * Falhas em uma faixa não derrubam a extensão (ela só fica sem aquela faixa).
     */
    private suspend fun loadStremioCatalogs(
        manifestUrl: String,
        manifest: ExtensionManifest
    ): List<MediaCategory> {
        val origin = runCatching { originOf(manifestUrl) }.getOrDefault("")
        if (origin.isEmpty()) return emptyList()
        return manifest.stremioCatalogs.mapNotNull { cat ->
            val endpoint = "${origin.trimEnd('/')}/catalog/${cat.type}/${cat.id}.json"
            val body = runCatching { fetch(endpoint) }.getOrNull() ?: return@mapNotNull null
            val items = parseStremioCatalogBody(body, origin)
            if (items.isEmpty()) return@mapNotNull null
            MediaCategory(
                id = "stremio-${cat.type}-${cat.id}",
                title = cat.name,
                subtitle = cat.type,
                items = items,
                providerId = "ext"
            )
        }
    }

    /** Interpreta um corpo `catalog/{tipo}/{id}.json` do Stremio (usado em testes). */
    fun parseStremioCatalogBody(body: String, posterBase: String): List<MediaItem> {
        val metas = JSONObject(body).optJSONArray("metas") ?: JSONArray()
        return (0 until metas.length()).mapNotNull { idx ->
            metas.optJSONObject(idx)?.let { parseStremioMeta(it, posterBase) }
        }
    }

    /** Converte um `meta` do Stremio em [MediaItem] (metadados: capa, título, ano). */
    private fun parseStremioMeta(obj: JSONObject, posterBase: String): MediaItem {
        val genres = obj.optJSONArray("genres")
        val poster = obj.stringOr("poster").ifEmpty { obj.stringOr("logo") }.ifEmpty { null }
        return MediaItem(
            id = obj.stringOr("id").ifEmpty { obj.stringOr("name") },
            title = obj.stringOr("name").ifEmpty { obj.stringOr("id") },
            description = obj.stringOr("description"),
            posterUrl = resolve(poster, posterBase),
            backdropUrl = resolve(obj.stringOr("background").ifEmpty { null }, posterBase),
            genre = if (genres != null && genres.length() > 0) genres.optString(0) else "Geral",
            year = obj.optInt("year", 0),
            rating = obj.stringOr("certification").ifEmpty { "L" },
            sources = emptyList(),
            subtitles = emptyList(),
            durationMs = 0L,
            episodes = emptyList()
        )
    }

    /** `scheme://host[:port]` — base dos endpoints de um manifesto Stremio. */
    private fun originOf(url: String): String {
        val parsed = URL(url)
        val port = if (parsed.port == -1) "" else ":${parsed.port}"
        return "${parsed.protocol}://${parsed.host}$port"
    }

    fun parseCategories(root: JSONObject, posterBase: String): List<MediaCategory> {
        val categoriesArr = root.optJSONArray("categories")
        if (categoriesArr != null) {
            return (0 until categoriesArr.length()).mapNotNull { idx ->
                val cat = categoriesArr.optJSONObject(idx) ?: return@mapNotNull null
                val itemsArr = cat.optJSONArray("items") ?: JSONArray()
                val items = (0 until itemsArr.length()).mapNotNull { j ->
                    itemsArr.optJSONObject(j)?.let { parseItem(it, posterBase) }
                }
                MediaCategory(
                    id = cat.stringOr("id").ifEmpty { "cat-$idx" },
                    title = cat.stringOr("title").ifEmpty { "Categoria" },
                    items = items,
                    providerId = "ext"
                )
            }
        }

        val itemsArr = root.optJSONArray("items")
        if (itemsArr != null) {
            val items = (0 until itemsArr.length()).mapNotNull { j ->
                itemsArr.optJSONObject(j)?.let { parseItem(it, posterBase) }
            }
            return listOf(
                MediaCategory("cat-ext", "Catálogo", items, providerId = "ext")
            )
        }
        return emptyList()
    }

    private fun parseItem(obj: JSONObject, posterBase: String): MediaItem {
        val episodesArr = obj.optJSONArray("episodes") ?: JSONArray()
        val episodes = (0 until episodesArr.length()).mapNotNull { idx ->
            episodesArr.optJSONObject(idx)?.let { parseEpisode(it, posterBase) }
        }
        return MediaItem(
            id = obj.stringOr("id").ifEmpty { obj.stringOr("title") },
            title = obj.stringOr("title"),
            description = obj.stringOr("description"),
            posterUrl = resolve(obj.stringOr("posterUrl").ifEmpty { null }, posterBase),
            backdropUrl = resolve(obj.stringOr("backdropUrl").ifEmpty { null }, posterBase),
            genre = obj.stringOr("genre").ifEmpty { "Geral" },
            year = obj.optInt("year", 0),
            rating = obj.stringOr("rating").ifEmpty { "L" },
            sources = parseSources(obj.optJSONArray("sources")),
            subtitles = parseSubtitles(obj.optJSONArray("subtitles")),
            durationMs = obj.optLong("durationMs", 0L),
            episodes = episodes
        )
    }

    private fun parseEpisode(obj: JSONObject, posterBase: String): Episode = Episode(
        id = obj.stringOr("id").ifEmpty { "ep-${obj.optInt("number", 0)}" },
        number = obj.optInt("number", 0),
        title = obj.stringOr("title"),
        description = obj.stringOr("description"),
        posterUrl = resolve(obj.stringOr("posterUrl").ifEmpty { null }, posterBase),
        sources = parseSources(obj.optJSONArray("sources")),
        subtitles = parseSubtitles(obj.optJSONArray("subtitles")),
        durationMs = obj.optLong("durationMs", 0L)
    )

    private fun parseSources(arr: JSONArray?): List<VideoSource> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val url = o.stringOr("url")
            if (url.isEmpty()) return@mapNotNull null
            VideoSource(
                url = url,
                mimeType = o.stringOr("mimeType").ifEmpty { guessMime(url) },
                label = o.stringOr("label").ifEmpty { "Fonte" }
            )
        }
    }

    private fun parseSubtitles(arr: JSONArray?): List<SubtitleTrack> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val url = o.stringOr("url")
            if (url.isEmpty()) return@mapNotNull null
            SubtitleTrack(
                url = url,
                language = o.stringOr("language").ifEmpty { "und" },
                label = o.stringOr("label").ifEmpty { "Legenda" },
                mimeType = o.stringOr("mimeType").ifEmpty { MediaMime.VTT }
            )
        }
    }

    // ----------------------------------------------------------------helpers

    private fun JSONObject.stringOr(key: String): String = optString(key, "")

    private fun guessMime(url: String): String = when {
        url.contains(".m3u8", ignoreCase = true) -> MediaMime.HLS
        url.contains(".mpd", ignoreCase = true) -> MediaMime.DASH
        url.contains(".mp4", ignoreCase = true) -> MediaMime.MP4
        else -> MediaMime.MP4
    }

    /** Resolve URLs relativas usando `posterBase`. */
    private fun resolve(url: String?, base: String): String? {
        if (url.isNullOrEmpty()) return null
        if (base.isEmpty()) return url
        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("asset:///")) {
            return url
        }
        return base.trimEnd('/') + "/" + url.trimStart('/')
    }

    private fun deriveId(url: String): String =
        url.removePrefix("https://")
            .removePrefix("http://")
            .replace(Regex("[^A-Za-z0-9-_]"), "-")
            .trim('-')
            .take(40)
            .ifEmpty { "ext" }
}
