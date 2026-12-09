package com.apptransmissor.app.media

import com.apptransmissor.app.media.download.DownloadLimits
import com.apptransmissor.app.media.download.extensionFor
import com.apptransmissor.app.media.download.fileNameFor
import com.apptransmissor.app.media.local.uploadedFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDownloaderTest {

    @Test
    fun limitePorVideoDeCincoHoras() {
        val cincoHoras = DownloadLimits.MAX_DURATION_MS
        assertEquals(5L * 60L * 60L * 1000L, cincoHoras)

        assertFalse(DownloadLimits.exceedsDuration(0L))
        assertFalse(DownloadLimits.exceedsDuration(cincoHoras))
        assertTrue(DownloadLimits.exceedsDuration(cincoHoras + 1))
    }

    @Test
    fun extensaoDoArquivo() {
        assertEquals("mp4", extensionFor("https://exemplo.com/video.mp4?token=abc"))
        assertEquals("mkv", extensionFor("https://exemplo.com/VIDEO.MKV"))
        assertEquals("webm", extensionFor("https://exemplo.com/a.webm#frag"))
        assertEquals("mp4", extensionFor("https://exemplo.com/sem-extensao"))
        assertEquals("mp4", extensionFor("https://exemplo.com/pasta/"))
    }

    @Test
    fun nomeDeArquivoSeguro() {
        assertEquals("Meu-vdeo.mp4", fileNameFor("Meu vídeo!/", "https://x/a.mp4"))
        assertEquals("video.mp4", fileNameFor("   ", "https://x/a.mp4"))
        assertEquals("Filme-2024.mkv", fileNameFor("Filme 2024", "https://x/a.mkv"))
    }

    @Test
    fun nomeDeArquivoDoUpload() {
        assertEquals("Filme-2024.mp4", uploadedFileName("Filme 2024.mp4"))
        assertEquals("video.mp4", uploadedFileName("   "))
        assertEquals("Clip.mkv", uploadedFileName("Clip.mkv"))
        assertEquals("Sem-extensao.mp4", uploadedFileName("Sem extensao"))
    }
}
