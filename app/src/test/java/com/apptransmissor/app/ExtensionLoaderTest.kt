package com.apptransmissor.app

import com.apptransmissor.app.content.extension.ExtensionLoader
import com.apptransmissor.app.data.model.MediaMime
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionLoaderTest {

    private val catalogJson = """
    {
      "id": "ext-teste",
      "name": "Provedor de Teste",
      "categories": [
        {
          "id": "filmes",
          "title": "Filmes",
          "items": [
            {
              "id": "f1",
              "title": "Filme Teste",
              "description": "Descricao",
              "posterUrl": "capa.jpg",
              "genre": "Acao",
              "year": 2024,
              "rating": "12",
              "sources": [ { "url": "https://exemplo.com/video.m3u8", "label": "1080p" } ],
              "subtitles": [
                { "url": "leg.vtt", "language": "pt-BR", "label": "Portugues", "mimeType": "text/vtt" }
              ]
            }
          ]
        },
        {
          "id": "series",
          "title": "Series",
          "items": [
            {
              "id": "s1",
              "title": "Serie Teste",
              "isSeries": true,
              "sources": [],
              "episodes": [
                { "id": "s1e1", "number": 1, "title": "Ep 1",
                  "sources": [ { "url": "https://exemplo.com/e1.mp4" } ] }
              ]
            }
          ]
        }
      ]
    }
    """.trimIndent()

    @Test
    fun parsesManifest() {
        val manifest = ExtensionLoader.parseManifest(
            catalogJson,
            "https://exemplo.com/manifest.json"
        )
        assertEquals("ext-teste", manifest.id)
        assertEquals("Provedor de Teste", manifest.name)
    }

    @Test
    fun parsesCategoriesAndResolvesRelativePosters() {
        val categories = ExtensionLoader.parseCategories(
            JSONObject(catalogJson),
            "https://exemplo.com/imagens/"
        )

        assertEquals(2, categories.size)

        val filme = categories[0].items[0]
        assertEquals("Filme Teste", filme.title)
        assertEquals(MediaMime.HLS, filme.sources[0].mimeType)
        assertEquals("https://exemplo.com/imagens/capa.jpg", filme.posterUrl)
        assertEquals("pt-BR", filme.subtitles[0].language)

        val serie = categories[1].items[0]
        assertTrue(serie.isSeries)
        assertEquals(MediaMime.MP4, serie.episodes[0].sources[0].mimeType)
    }

    @Test
    fun parsesFlatItemsList() {
        val body = """{"items":[{"id":"a","title":"A","sources":[{"url":"https://x/a.mp4"}]}]}"""
        val categories = ExtensionLoader.parseCatalogBody(body, "")

        assertEquals(1, categories.size)
        assertEquals("a", categories[0].items[0].id)
    }

    @Test
    fun derivesIdFromNameWhenMissing() {
        val body = """{"name":"Fonte Sem Id","items":[]}"""
        val manifest = ExtensionLoader.parseManifest(body, "https://exemplo.com/f.json")
        assertTrue(manifest.id.isNotEmpty())
    }

    @Test
    fun detectsStremioManifest() {
        val body = """
        {
          "id": "com.example.addon",
          "version": "1.0.0",
          "name": "Addon de Teste",
          "description": "Manifesto no padrao Stremio",
          "catalogs": [
            { "type": "movie", "id": "top", "name": "Top Filmes" },
            { "type": "series", "id": "popular", "name": "Populares" }
          ],
          "resources": ["catalog", "meta"],
          "types": ["movie", "series"]
        }
        """.trimIndent()

        val manifest = ExtensionLoader.parseManifest(body, "https://addon.exemplo.com/manifest.json")

        assertTrue(manifest.isStremio)
        assertEquals(2, manifest.stremioCatalogs.size)
        assertEquals("movie", manifest.stremioCatalogs[0].type)
        assertEquals("top", manifest.stremioCatalogs[0].id)
        assertEquals(listOf("movie", "series"), manifest.stremioTypes)
    }

    @Test
    fun customManifestIsNotDetectedAsStremio() {
        val manifest = ExtensionLoader.parseManifest(catalogJson, "https://exemplo.com/manifest.json")
        assertTrue(!manifest.isStremio)
        assertTrue(manifest.stremioCatalogs.isEmpty())
    }

    @Test
    fun parsesStremioCatalogMetas() {
        val body = """
        {
          "metas": [
            {
              "id": "tt0111161",
              "type": "movie",
              "name": "Um Sonho de Liberdade",
              "description": "Descricao",
              "poster": "https://img.exemplo.com/tt0111161.jpg",
              "background": "/bg/tt0111161.jpg",
              "year": 1994,
              "genres": ["Drama", "Crime"],
              "certification": "14"
            }
          ]
        }
        """.trimIndent()

        val items = ExtensionLoader.parseStremioCatalogBody(
            body,
            "https://addon.exemplo.com"
        )

        assertEquals(1, items.size)
        val item = items[0]
        assertEquals("tt0111161", item.id)
        assertEquals("Um Sonho de Liberdade", item.title)
        assertEquals(1994, item.year)
        assertEquals("Drama", item.genre)
        assertEquals("14", item.rating)
        assertEquals("https://img.exemplo.com/tt0111161.jpg", item.posterUrl)
        // Fundo relativo resolvido contra a origem do addon.
        assertEquals("https://addon.exemplo.com/bg/tt0111161.jpg", item.backdropUrl)
        // Stremio (Cinemeta/anime-kitsu) so traz metadados: nada de fontes.
        assertTrue(item.sources.isEmpty())
        assertTrue(!item.isSeries)
    }

    @Test
    fun normalizeUrlKeepsExactAddress() {
        // O app NAO acrescenta caminhos como /catalog.json ou /manifest.json.
        assertEquals(
            "https://exemplo.com/catalogo.json",
            ExtensionLoader.normalizeUrl("https://exemplo.com/catalogo.json")
        )
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/catalog.json",
            ExtensionLoader.normalizeUrl(
                "https://github.com/user/repo/blob/main/catalog.json"
            )
        )
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/catalog.json",
            ExtensionLoader.normalizeUrl(
                "  https://github.com/user/repo/blob/main/catalog.json\n"
            )
        )
    }
}
