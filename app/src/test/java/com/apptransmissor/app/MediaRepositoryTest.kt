package com.apptransmissor.app

import com.apptransmissor.app.data.repository.MediaRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaRepositoryTest {

    @Test
    fun catalogHasContent() {
        val categories = MediaRepository.categories()
        assertTrue(categories.isNotEmpty())
        assertTrue(categories.all { it.items.isNotEmpty() })
    }

    @Test
    fun supportsHlsDashAndMp4() {
        val sources = MediaRepository.allItems().flatMap { it.sources } +
            MediaRepository.allItems().flatMap { item -> item.episodes.flatMap { it.sources } }

        val mimeTypes = sources.map { it.mimeType }.toSet()
        assertTrue(mimeTypes.any { it.contains("mpegURL") })
        assertTrue(mimeTypes.any { it.contains("dash") })
        assertTrue(mimeTypes.any { it.contains("mp4") })
    }

    @Test
    fun findByIdReturnsItem() {
        val item = MediaRepository.findById("bbb-hls")
        assertNotNull(item)
        assertEquals("Big Buck Bunny (HLS)", item!!.title)
    }

    @Test
    fun nextEpisodeAdvancesAndStopsAtEnd() {
        val series = MediaRepository.allItems().first { it.isSeries }
        val first = series.episodes.first()

        val next = MediaRepository.nextEpisode(series, first.id)
        assertNotNull(next)
        assertEquals(2, next!!.number)

        val last = series.episodes.last()
        assertNull(MediaRepository.nextEpisode(series, last.id))
    }
}
