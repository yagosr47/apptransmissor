package com.apptransmissor.app.media.local

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.apptransmissor.app.media.download.DownloadLimits
import com.apptransmissor.app.media.download.MediaDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Importa um vídeo que já está no celular (arquivo local) para a pasta servida à TV.
 *
 * O arquivo é copiado para `filesDir/downloads` e passa a ser transmitido como
 * `http://<ip-do-celular>:8899/<arquivo>` — sem transcodificação.
 */
class LocalFileUploader(private val context: Context) {

    suspend fun import(uri: Uri, displayName: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            val name = uploadedFileName(displayName ?: uri.lastPathSegment ?: "video")
            val directory = File(context.filesDir, MediaDownloader.DIRECTORY).apply { mkdirs() }
            val target = uniqueFile(directory, name)

            runCatching {
                durationMs(uri)?.let {
                    if (DownloadLimits.exceedsDuration(it)) error("Vídeo excede o limite de 5 horas")
                }

                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Não foi possível abrir o arquivo")
                var copied = 0L
                input.use { source ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            val read = source.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (copied > DownloadLimits.MAX_BYTES) {
                                error("Arquivo grande demais para transmitir")
                            }
                        }
                    }
                }
                if (copied == 0L) error("Arquivo vazio")
                // Deixa o MP4 "fast start" (moov antes do mdat) para a TV começar a
                // exibir sem ler o arquivo inteiro. Não transcodifica.
                Mp4FastStart.prepare(target)
            }.onFailure { error ->
                runCatching { if (target.exists()) target.delete() }
                android.util.Log.w("LocalFileUploader", "Falha ao importar: ${error.message}")
            }
        }

    /** Duração em ms do arquivo (ou `null` se não for possível ler). */
    private fun durationMs(uri: Uri): Long? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    private fun uniqueFile(directory: File, name: String): File {
        var candidate = File(directory, name)
        if (!candidate.exists()) return candidate
        val base = candidate.nameWithoutExtension
        val ext = candidate.extension
        var suffix = 1
        while (candidate.exists() && suffix < 100) {
            candidate = File(directory, "$base-$suffix.${ext}")
            suffix++
        }
        return candidate
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}

/** Nome de arquivo seguro a partir do nome exibido pelo seletor. */
internal fun uploadedFileName(displayName: String): String {
    // "Filme 2024.mp4" -> "Filme-2024.mp4"
    val ext = displayName.substringAfterLast('.', "").lowercase()
    val base = displayName.substringBeforeLast('.', displayName)
        .replace(Regex("[^A-Za-z0-9._ -]"), "")
        .trim()
        .replace(Regex("\\s+"), "-")
        .take(60)
        .ifBlank { "video" }
    val safeExt = if (ext.length in 2..5 && ext.none { it.isWhitespace() }) ext else "mp4"
    return "$base.$safeExt"
}
