package com.apptransmissor.app.media

import com.apptransmissor.app.media.local.Mp4FastStart
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

/**
 * O cenário da tela preta: vídeos com o `moov` no fim precisam ser reescritos com
 * o `moov` antes do `mdat` para a TV começar a exibir sem ler o arquivo inteiro.
 */
class Mp4FastStartTest {

    @Test
    fun reescreveMoovParaOPrincipioEAjustaStco() {
        val mdatData = ByteArray(64) { 0x42 }
        val ftyp = atom("ftyp", payload("isom", int(0), "isom", "mp41"))
        val mdat = atom("mdat", mdatData)
        val moov = box("moov", box("trak", box("mdia", box("minf", box("stbl", stco(32))))))

        val dir = Files.createTempDirectory("apptransmissor-faststart").toFile()
        val input = File(dir, "input.mp4").apply { writeBytes(ftyp + mdat + moov) }
        val output = File(dir, "output.mp4")

        assertFalse(Mp4FastStart.isFastStart(input))

        val result = Mp4FastStart.fastStart(input, output)

        assertTrue(result != null)
        assertTrue(Mp4FastStart.isFastStart(output))
        // Novo layout: ftyp | moov | mdat → dados do mdat em ftyp + moov + 8.
        val expected = ftyp.size + moov.size + 8
        assertEquals(listOf(expected), stcoEntries(output.readBytes()))
    }

    @Test
    fun offsetsApontamParaOsMesmosDados() {
        val mdatData = ByteArray(256) { (it * 7).toByte() }
        val ftyp = atom("ftyp", payload("isom", int(0), "isom", "mp41"))
        val mdat = atom("mdat", mdatData)
        val moov = box("moov", box("trak", box("mdia", box("minf", box("stbl", stco(32))))))

        val dir = Files.createTempDirectory("apptransmissor-faststart").toFile()
        val input = File(dir, "in.mp4").apply { writeBytes(ftyp + mdat + moov) }
        val output = File(dir, "out.mp4")
        Mp4FastStart.fastStart(input, output)

        val outBytes = output.readBytes()
        val patched = stcoEntries(outBytes).single()
        // O offset do chunk deve apontar para os mesmos bytes de mídia.
        assertArrayEquals(
            input.readBytes().copyOfRange(32, 32 + mdatData.size),
            outBytes.copyOfRange(patched, patched + mdatData.size)
        )
    }

    @Test
    fun prepareNaoAlteraArquivoJaFastStart() {
        val ftyp = atom("ftyp", payload("isom", int(0), "isom", "mp41"))
        val moov = box("moov", box("trak", box("mdia", box("minf", box("stbl", stco(32))))))
        val mdat = atom("mdat", ByteArray(32))

        val dir = Files.createTempDirectory("apptransmissor-faststart").toFile()
        val file = File(dir, "ok.mp4").apply { writeBytes(ftyp + moov + mdat) }

        assertTrue(Mp4FastStart.isFastStart(file))
        assertEquals(file, Mp4FastStart.prepare(file))
        assertEquals(file.length(), Mp4FastStart.prepare(file).length())
    }

    @Test
    fun prepareDevolveOriginalSeNaoForMp4() {
        val dir = Files.createTempDirectory("apptransmissor-faststart").toFile()
        val file = File(dir, "texto.txt").apply { writeText("não é um mp4") }
        assertEquals(file, Mp4FastStart.prepare(file))
    }

    // ----------------------------------------------------------------- helpers

    private fun int(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(value).array()

    private fun payload(vararg parts: Any): ByteArray = parts.map { part ->
        when (part) {
            is String -> part.toByteArray(Charsets.US_ASCII)
            is Int -> int(part)
            is ByteArray -> part
            else -> error("tipo não suportado: $part")
        }
    }.reduce { a, b -> a + b }

    private fun atom(type: String, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(out.size)
        bb.put(type.toByteArray(Charsets.US_ASCII))
        bb.put(payload)
        return out
    }

    private fun box(type: String, vararg children: ByteArray): ByteArray =
        atom(type, children.reduce { a, b -> a + b })

    private fun stco(vararg entries: Int): ByteArray {
        val bb = ByteBuffer.allocate(8 + entries.size * 4).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(0) // version + flags
        bb.putInt(entries.size)
        entries.forEach { bb.putInt(it) }
        return atom("stco", bb.array())
    }

    /** Entradas de todos os átomos `stco`, percorrendo os contêineres. */
    private fun stcoEntries(bytes: ByteArray): List<Int> {
        val out = mutableListOf<Int>()
        walk(bytes, 0, bytes.size, out, 0)
        return out
    }

    private fun walk(bytes: ByteArray, start: Int, end: Int, out: MutableList<Int>, depth: Int) {
        if (depth > 6) return
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        var offset = start
        while (offset + 8 <= end) {
            val size = bb.getInt(offset).toLong() and 0xFFFFFFFFL
            val type = String(bytes, offset + 4, 4, Charsets.US_ASCII)
            if (size < 8 || offset + size > end) return
            val payloadStart = offset + 8
            if (type == "stco") {
                val count = bb.getInt(payloadStart + 4)
                for (i in 0 until count) {
                    out += bb.getInt(payloadStart + 8 + i * 4)
                }
            } else if (type in setOf("moov", "trak", "mdia", "minf", "stbl")) {
                walk(bytes, payloadStart, (offset + size).toInt(), out, depth + 1)
            }
            offset += size.toInt()
        }
    }
}
