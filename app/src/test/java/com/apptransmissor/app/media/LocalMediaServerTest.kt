package com.apptransmissor.app.media

import com.apptransmissor.app.media.local.LocalMediaServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

class LocalMediaServerTest {

    @Test
    fun serveArquivoCompleto() {
        withServer { server, dir ->
            val bytes = ByteArray(8192) { it.toByte() }
            File(dir, "video.mp4").writeBytes(bytes)

            val conn = get(server.boundPort, "/video.mp4")
            assertEquals(200, conn.responseCode)
            assertEquals(bytes.size.toLong(), conn.contentLengthLong)
            assertArrayEquals(bytes, conn.inputStream.readBytes())
        }
    }

    @Test
    fun suportaRangeParaSeek() {
        withServer { server, dir ->
            val bytes = ByteArray(4096) { it.toByte() }
            File(dir, "video.mp4").writeBytes(bytes)

            val conn = get(server.boundPort, "/video.mp4", "bytes=10-19")
            assertEquals(206, conn.responseCode)
            assertEquals(10L, conn.contentLengthLong)
            assertArrayEquals(bytes.copyOfRange(10, 20), conn.inputStream.readBytes())
        }
    }

    @Test
    fun recusaPathTraversal() {
        withServer { server, dir ->
            File(dir, "segredo.mp4").writeBytes(byteArrayOf(1, 2, 3))

            assertEquals(404, get(server.boundPort, "/..").responseCode)
            assertEquals(404, get(server.boundPort, "/nao-existe.mp4").responseCode)
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun withServer(block: (LocalMediaServer, File) -> Unit) {
        val dir = Files.createTempDirectory("apptransmissor-media").toFile()
        val server = LocalMediaServer(dir, port = 0)
        server.start()
        try {
            val port = waitForBoundPort(server)
            waitForPort(port)
            block(server, dir)
        } finally {
            server.stop()
            dir.deleteRecursively()
        }
    }

    private fun waitForBoundPort(server: LocalMediaServer, timeoutMs: Long = 5_000L): Int {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val port = server.boundPort
            if (port > 0) return port
            Thread.sleep(50)
        }
        throw AssertionError("Servidor não escutou em nenhuma porta")
    }

    private fun waitForPort(port: Int, timeoutMs: Long = 5_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val ok = runCatching { java.net.Socket("127.0.0.1", port).close() }.isSuccess
            if (ok) return
            Thread.sleep(50)
        }
        throw AssertionError("Porta $port não respondeu")
    }

    private fun get(port: Int, path: String, range: String? = null): HttpURLConnection {
        val conn = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        conn.connectTimeout = 5_000
        conn.readTimeout = 5_000
        if (range != null) conn.setRequestProperty("Range", range)
        return conn
    }
}
