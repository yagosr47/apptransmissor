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
}
