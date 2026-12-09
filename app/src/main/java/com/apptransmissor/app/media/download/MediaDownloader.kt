package com.apptransmissor.app.media.download

import android.content.Context
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.data.model.VideoSource
import com.apptransmissor.app.media.local.Mp4FastStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Limites e regras do download direto.
 *
 * O app **não transcodifica**: baixa o arquivo original da fonte, na qualidade em
 * que ele estiver (1080p/4K), e o serve para a TV em `http`.
 */
object DownloadLimits {

    /** Limite por vídeo: 5 horas. */
    const val MAX_DURATION_MS = 5L * 60L * 60L * 1000L

    /** Rede de segurança contra arquivos sem `durationMs` conhecido: 20 GB. */
    const val MAX_BYTES = 20L * 1024L * 1024L * 1024L

    /** `true` quando a duração conhecida excede o limite por vídeo. */
    fun exceedsDuration(durationMs: Long): Boolean =
        durationMs > 0L && durationMs > MAX_DURATION_MS
}

/** Pedido de download de um arquivo direto (MP4 e afins). */
data class DownloadRequest(
    val source: VideoSource,
    val title: String,
    /** Duração conhecida da mídia (0 = desconhecida) — usada no limite de 5 horas. */
    val expectedDurationMs: Long = 0L
)

/** Extensão do arquivo a partir da URL (padrão `mp4`). */
internal fun extensionFor(url: String): String {
    val path = url.substringBefore('?').substringBefore('#')
    val name = path.substringAfterLast('/')
    val ext = name.substringAfterLast('.', "")
    return if (ext.length in 2..5 && ext.none { it.isWhitespace() }) {
        ext.lowercase()
    } else {
        "mp4"
    }
}

/** Nome de arquivo seguro e estável para o título. */
internal fun fileNameFor(title: String, url: String): String {
    val base = title.ifBlank { "video" }
        .replace(Regex("[^A-Za-z0-9._ -]"), "")
        .trim()
        .replace(Regex("\\s+"), "-")
        .take(60)
        .ifBlank { "video" }
    return "$base.${extensionFor(url)}"
}

/**
 * Baixa um arquivo direto para `filesDir/downloads/`.
 *
 * Regras:
 *  - apenas arquivos progressivos (MP4, MKV, WebM…); HLS/DASH precisam de outro fluxo;
 *  - respeita [DownloadLimits.MAX_DURATION_MS] (5 horas) e [DownloadLimits.MAX_BYTES];
 *  - não transcodifica: o arquivo vai para a TV exatamente como foi baixado.
 */
class MediaDownloader(private val context: Context) {

    suspend fun download(
        request: DownloadRequest,
        onProgress: (bytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            validate(request)

            val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
            val file = File(directory, fileNameFor(request.title, request.source.url))

            // Já baixado: reutiliza (idempotente por título).
            if (file.exists() && file.length() > 0L) {
                onProgress(file.length(), file.length())
                return@runCatching file
            }

            var wrote = false
            var succeeded = false
            val connection = (URL(request.source.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) error("HTTP $code ao baixar o vídeo")

                val total = connection.contentLengthLong
                if (total > DownloadLimits.MAX_BYTES) {
                    error("Arquivo grande demais para download")
                }

                var copied = 0L
                connection.inputStream.use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            wrote = true
                            output.write(buffer, 0, read)
                            copied += read
                            if (copied > DownloadLimits.MAX_BYTES) {
                                error("Download interrompido: limite de 20 GB atingido")
                            }
                            onProgress(copied, total)
                        }
                    }
                }
                if (copied == 0L) error("Arquivo vazio")
                succeeded = true
                // Mesmo preparo do upload: moov antes do mdat, sem transcodificar.
                Mp4FastStart.prepare(file)
            } finally {
                connection.disconnect()
                // Não deixa arquivo parcial para trás.
                if (wrote && !succeeded) runCatching { if (file.exists()) file.delete() }
            }
        }.onFailure { error ->
            android.util.Log.w("MediaDownloader", "Falha no download: ${error.message}")
        }
    }

    private fun validate(request: DownloadRequest) {
        if (request.source.url.isBlank()) error("Fonte sem URL")
        val mime = request.source.mimeType
        if (mime == MediaMime.HLS || mime == MediaMime.DASH) {
            error("Download direto é só para arquivos (MP4); HLS/DASH precisam de outro fluxo")
        }
        if (DownloadLimits.exceedsDuration(request.expectedDurationMs)) {
            error("Vídeo excede o limite de 5 horas")
        }
    }

    companion object {
        /** Pasta (dentro de `filesDir`) onde os vídeos baixados ficam. */
        const val DIRECTORY = "downloads"

        private const val USER_AGENT = "AppTransmissor-Download/1.0"
        private const val TIMEOUT_MS = 20_000
        private const val BUFFER_BYTES = 64 * 1024
    }
}
