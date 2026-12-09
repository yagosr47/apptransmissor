package com.apptransmissor.app.media.local

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Prepara arquivos MP4 para streaming na TV ("fast start").
 *
 * Muitos vídeos gravados no celular ou baixados têm o átomo `moov` (o índice de
 * mídia: codecs, duração e posição de cada quadro) no **fim** do arquivo. Um
 * player que baixa o arquivo por HTTP precisa, então, ler o arquivo inteiro antes
 * de exibir o primeiro quadro — na TV isso aparece como tela preta e sem som.
 *
 * Esta classe reescreve o MP4 com o `moov` **antes** do `mdat`, corrigindo os
 * offsets de chunk (`stco`/`co64`). **Não transcodifica**: os dados de áudio/vídeo
 * são copiados byte a byte, sem nenhuma perda de qualidade.
 */
object Mp4FastStart {

    private const val ATOM_FTYP = "ftyp"
    private const val ATOM_MOOV = "moov"
    private const val ATOM_MDAT = "mdat"
    private const val ATOM_STCO = "stco"
    private const val ATOM_CO64 = "co64"

    /** Átomos que contêm outros átomos (percorridos na busca por `stco`/`co64`). */
    private val CONTAINERS = setOf(
        "moov", "trak", "mdia", "minf", "stbl", "edts", "dinf", "udta", "mvex",
        "moof", "traf", "mfra"
    )

    /**
     * Garante que [file] está em fast start. Se já estiver, devolve o próprio
     * arquivo; se não der para reescrever, devolve o original (a TV tenta mesmo
     * assim). A operação é segura: só troca o arquivo se o resultado for válido.
     */
    fun prepare(file: File): File = runCatching {
        if (!file.isFile || file.length() <= 8L) return@runCatching file
        if (isFastStart(file)) return@runCatching file
        val tmp = File(file.parentFile, file.name + ".faststart")
        val out = fastStart(file, tmp)
        if (out == null || !out.isFile || out.length() <= 0L) {
            runCatching { tmp.delete() }
            return@runCatching file
        }
        if (out != file && file.delete()) {
            if (out.renameTo(file)) file else out
        } else {
            out
        }
    }.getOrDefault(file)

    /** `true` quando o `moov` já aparece antes do `mdat`. */
    fun isFastStart(file: File): Boolean {
        val atoms = readTopLevelAtoms(file) ?: return true
        val moov = atoms.indexOfFirst { it.type == ATOM_MOOV }
        val mdat = atoms.indexOfFirst { it.type == ATOM_MDAT }
        if (moov < 0 || mdat < 0) return true
        return moov < mdat
    }

    /**
     * Reescreve [input] em [output] com o `moov` antes do `mdat`.
     * Retorna `null` se o arquivo não for um MP4 suportado.
     */
    fun fastStart(input: File, output: File): File? {
        val atoms = readTopLevelAtoms(input) ?: return null
        val moov = atoms.firstOrNull { it.type == ATOM_MOOV } ?: return null
        val mdat = atoms.firstOrNull { it.type == ATOM_MDAT } ?: return null
        if (moov.offset < mdat.offset) return input

        // Ordem de saída: tudo o que vem antes do `mdat`, depois o `moov`, depois o
        // `mdat` e o restante — assim o player já encontra o índice de mídia.
        val order = atoms.filter { it.type != ATOM_MOOV }.toMutableList()
        val mdatIndex = order.indexOfFirst { it.type == ATOM_MDAT }
        if (mdatIndex < 0) return null
        order.add(mdatIndex, moov)

        // Offset dos dados do `mdat` no arquivo de saída.
        var written = 0L
        var newMdatData = -1L
        for (atom in order) {
            if (atom.type == ATOM_MDAT) {
                newMdatData = written + atom.headerSize
                break
            }
            written += atom.size
        }
        if (newMdatData < 0L) return null

        val oldMdatData = mdat.offset + mdat.headerSize
        val delta = newMdatData - oldMdatData

        runCatching { output.parentFile?.mkdirs() }
        RandomAccessFile(input, "r").use { src ->
            RandomAccessFile(output, "rw").use { dst ->
                dst.setLength(0L)
                order.forEach { atom ->
                    if (atom.type == ATOM_MOOV) {
                        dst.write(patchMoov(src, atom, delta))
                    } else {
                        copyAtom(src, dst, atom)
                    }
                }
                dst.fd.sync()
            }
        }
        return if (isFastStart(output) && output.length() > 0L) output else null
    }

    // ------------------------------------------------------------------ interno

    private data class Atom(
        val type: String,
        val offset: Long,
        val headerSize: Int,
        /** Tamanho total do átomo (cabeçalho + payload). */
        val size: Long
    )

    /** Lê os átomos de nível superior; `null` se o arquivo não parecer um MP4. */
    private fun readTopLevelAtoms(file: File): List<Atom>? {
        if (!file.isFile || file.length() <= 8L) return null
        val atoms = mutableListOf<Atom>()
        RandomAccessFile(file, "r").use { raf ->
            val length = raf.length()
            var offset = 0L
            while (offset + 8L <= length) {
                raf.seek(offset)
                val size32 = raf.readInt()
                val typeBytes = ByteArray(4)
                raf.readFully(typeBytes)
                val type = typeBytes.toAscii()
                var size = size32.toLong() and 0xFFFFFFFFL
                var header = 8
                if (size32 == 1) {
                    if (offset + 16L > length) return null
                    size = raf.readLong()
                    header = 16
                } else if (size32 == 0) {
                    size = length - offset
                }
                if (size < header || offset + size > length) return null
                if (type.isEmpty() || type.any { it.code !in 32..126 }) return null
                atoms += Atom(type, offset, header, size)
                offset += size
            }
        }
        return atoms
    }

    private fun copyAtom(src: RandomAccessFile, dst: RandomAccessFile, atom: Atom) {
        if (atom.size <= 0L) return
        val buffer = ByteArray(BUFFER_BYTES)
        var remaining = atom.size
        src.seek(atom.offset)
        while (remaining > 0L) {
            val read = src.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read <= 0) break
            dst.write(buffer, 0, read)
            remaining -= read
        }
    }

    /** Copia o átomo `moov` corrigindo os offsets de chunk. */
    private fun patchMoov(src: RandomAccessFile, moov: Atom, delta: Long): ByteArray {
        val payloadSize = (moov.size - moov.headerSize).coerceAtLeast(0L)
        val payload = ByteArray(payloadSize.toInt())
        src.seek(moov.offset + moov.headerSize)
        src.readFully(payload)
        patchSampleTables(payload, delta)

        val out = ByteArray((moov.headerSize + payloadSize).toInt())
        val header = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
        if (moov.headerSize == 16) {
            header.putInt(1)
            header.put(ATOM_MOOV.toByteArray(Charsets.US_ASCII))
            header.putLong(moov.size)
        } else {
            header.putInt(moov.size.toInt())
            header.put(ATOM_MOOV.toByteArray(Charsets.US_ASCII))
        }
        System.arraycopy(payload, 0, out, moov.headerSize, payload.size)
        return out
    }

    /** Percorre os átomos do `moov` corrigindo `stco` (4 bytes) e `co64` (8 bytes). */
    private fun patchSampleTables(buffer: ByteArray, delta: Long) {
        patchAtoms(buffer, 0, buffer.size, delta, depth = 0)
    }

    private fun patchAtoms(buffer: ByteArray, start: Int, end: Int, delta: Long, depth: Int) {
        if (depth > MAX_DEPTH) return
        var offset = start
        while (offset + 8 <= end) {
            val bb = ByteBuffer.wrap(buffer).order(ByteOrder.BIG_ENDIAN)
            val size32 = bb.getInt(offset)
            val type = ByteArray(4).apply { bb.position(offset + 4); bb.get(this) }.toAscii()
            var size = size32.toLong() and 0xFFFFFFFFL
            var header = 8
            if (size32 == 1) {
                if (offset + 16 > end) return
                size = bb.getLong(offset + 8)
                header = 16
            }
            if (size < header || offset + size > end) return
            val payloadStart = offset + header
            when (type) {
                ATOM_STCO -> patchEntries(buffer, payloadStart, size - header, 4, delta)
                ATOM_CO64 -> patchEntries(buffer, payloadStart, size - header, 8, delta)
                else -> if (type in CONTAINERS) {
                    patchAtoms(buffer, payloadStart, (offset + size).toInt(), delta, depth + 1)
                }
            }
            offset += size.toInt()
        }
    }

    /** Soma [delta] em cada entrada de `stco`/`co64`. */
    private fun patchEntries(buffer: ByteArray, start: Int, size: Long, entryBytes: Int, delta: Long) {
        if (size < 8L) return
        val bb = ByteBuffer.wrap(buffer).order(ByteOrder.BIG_ENDIAN)
        val count = bb.getInt(start + 4)
        val entriesSize = count.toLong() * entryBytes
        if (entriesSize < 0L || 8L + entriesSize > size) return
        for (i in 0 until count) {
            val at = start + 8 + i * entryBytes
            if (entryBytes == 4) {
                val value = bb.getInt(at).toLong() and 0xFFFFFFFFL
                bb.putInt(at, (value + delta).toInt())
            } else {
                val value = bb.getLong(at)
                bb.putLong(at, value + delta)
            }
        }
    }

    private fun ByteArray.toAscii(): String = String(this, Charsets.US_ASCII)

    private const val BUFFER_BYTES = 1024 * 1024
    private const val MAX_DEPTH = 6
}
