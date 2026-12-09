package com.apptransmissor.app

import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogFilterTest {

    private fun item(id: String, title: String, genre: String) = MediaItem(
        id = id,
        title = title,
        description = "",
        posterUrl = null,
        backdropUrl = null,
        genre = genre,
        year = 2024,
        rating = "L",
        sources = emptyList(),
        subtitles = emptyList(),
        durationMs = 0,
        episodes = emptyList()
    )

    private val categories = listOf(
        MediaCategory("c1", "Filmes", listOf(item("1", "Big Buck Bunny", "Animação"))),
        MediaCategory("c2", "Animes", listOf(item("2", "Naruto", "Ação")))
    )

    @Test
    fun blankQueryReturnsEverything() {
        assertEquals(categories, CatalogRepository.filter(categories, ""))
        assertEquals(categories, CatalogRepository.filter(categories, "   "))
    }

    @Test
    fun filtersByTitleIgnoreCase() {
        val result = CatalogRepository.filter(categories, "naruto")
        assertEquals(1, result.size)
        assertEquals("c2", result[0].id)
    }

    @Test
    fun filtersByGenre() {
        val result = CatalogRepository.filter(categories, "animação")
        assertEquals(1, result.size)
        assertEquals("c1", result[0].id)
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertTrue(CatalogRepository.filter(categories, "xyz").isEmpty())
    }
}
