package com.apptransmissor.app.media.local

import com.apptransmissor.app.data.model.MediaMime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Servidor HTTP mínimo que roda no **celular** e serve para a TV os vídeos baixados
 * em `filesDir/downloads`.
 *
 * A TV busca `http://<ip-do-celular>:8899/<arquivo>` e o ExoPlayer da TV faz o
 * playback direto do arquivo — sem transcodificação e sem espelhamento de tela.
 *
 * Suporta requisições `Range` (necessário para seek/arranque do player) e expõe
 * [requests]/[lastRequest] para o celular saber se a TV realmente baixou o arquivo.
 */
class LocalMediaServer(
    private val directory: File,
    private val port: Int = DEFAULT_PORT
) {

    private val running = AtomicBoolean(false)
    private var executor: ExecutorService? = null
    private var serverSocket: ServerSocket? = null

    private val _requests = MutableStateFlow(0)
    /** Quantas vezes um aparelho pediu um arquivo servido. */
    val requests: StateFlow<Int> = _requests.asStateFlow()

    private val _lastRequest = MutableStateFlow<String?>(null)
    /** Caminho do último arquivo pedido (para diagnóstico). */
    val lastRequest: StateFlow<String?> = _lastRequest.asStateFlow()

    /** Porta efetivamente escutada (útil quando `port` é 0, porta efêmera). */
    val boundPort: Int get() = serverSocket?.localPort ?: port

    val isRunning: Boolean get() = running.get()

    fun start() {
        if (!running.compareAndSet(false, true)) return
        // Liga o socket na hora (a URL já sai com a porta certa). Se a porta
        // padrão estiver ocupada, usa uma livre.
        val socket = bind(port) ?: bind(0)
        if (socket == null) {
            running.set(false)
            android.util.Log.w("LocalMediaServer", "Não foi possível abrir uma porta para servir os vídeos")
            return
        }
        serverSocket = socket
        val pool = Executors.newCachedThreadPool()
        executor = pool
        android.util.Log.i(
            "LocalMediaServer",
            "Servindo ${directory.absolutePath} na porta ${socket.localPort}"
        )
        Thread({ acceptLoop(socket, pool) }, "LocalMediaServer").start()
    }

    private fun acceptLoop(socket: ServerSocket, pool: ExecutorService) {
        runCatching {
            while (running.get()) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                pool.execute { serve(client) }
            }
        }.onFailure {
            android.util.Log.w("LocalMediaServer", "Falha no servidor: ${it.message}")
        }.also { running.set(false) }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor?.shutdown()
        executor = null
    }

    // ---------------------------------------------------------------- interna

    private fun bind(port: Int): ServerSocket? = runCatching {
        ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(port))
        }
    }.getOrNull()

    private fun serve(client: Socket) {
        runCatching {
            client.use { socket ->
                socket.soTimeout = TIMEOUT_MS
                val input = BufferedReader(
                    InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1)
                )
                val requestLine = input.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return

                val method = parts[0].uppercase()
                var range: String? = null
                while (true) {
                    val line = input.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        range = line.substringAfter(':').trim()
                    }
                }

                val path = parts[1].substringBefore('?')
                val file = resolve(path) ?: run {
                    writeResponse(socket, 404, "text/plain; charset=utf-8", "Not found".toByteArray())
                    return
                }

                _requests.value += 1
                _lastRequest.value = file.name

                val type = contentType(file)
                val length = file.length()

                if (method == "HEAD") {
                    socket.getOutputStream().apply {
                        write(header(200, type, length, null).toByteArray())
                        flush()
                    }
                    return
                }

                val rangeSpec = range?.takeIf { it.startsWith("bytes=") }
                if (rangeSpec != null) {
                    writePartial(socket, file, type, length, rangeSpec.removePrefix("bytes="))
                } else {
                    socket.getOutputStream().apply {
                        write(header(200, type, length, null).toByteArray())
                        flush()
                    }
                    file.inputStream().use { input ->
                        input.copyTo(socket.getOutputStream())
                    }
                    // Garante que o último trecho saia antes de fechar o socket.
                    runCatching { socket.getOutputStream().flush() }
                }
            }
        }.onFailure {
            android.util.Log.w("LocalMediaServer", "Erro ao atender: ${it.message}")
        }
    }

    private fun writePartial(
        socket: Socket,
        file: File,
        type: String,
        length: Long,
        spec: String
    ) {
        val start = spec.substringBefore('-').toLongOrNull() ?: 0L
        val endRaw = spec.substringAfter('-', "")
        val end = if (endRaw.isEmpty()) length - 1 else endRaw.toLongOrNull() ?: (length - 1)
        val last = end.coerceAtMost(length - 1)

        if (start >= length || start > last) {
            writeResponse(socket, 416, "text/plain; charset=utf-8", ByteArray(0))
            return
        }

        val count = last - start + 1
        socket.getOutputStream().apply {
            write(header(206, type, count, "bytes $start-$last/$length").toByteArray())
            flush()
        }
        file.inputStream().use { input ->
            input.skip(start)
            copyUpTo(input, socket.getOutputStream(), count)
        }
    }

    private fun writeResponse(socket: Socket, status: Int, type: String, body: ByteArray) {
        socket.getOutputStream().apply {
            write(header(status, type, body.size.toLong(), null).toByteArray())
            flush()
            write(body)
            flush()
        }
    }

    /** Resolve `/<arquivo>` para dentro de `downloads/` (sem path traversal). */
    private fun resolve(rawPath: String): File? {
        val decoded = runCatching {
            URLDecoder.decode(rawPath, StandardCharsets.UTF_8.name())
        }.getOrDefault(rawPath)
        val name = decoded.removePrefix("/").substringBefore('/')
        if (name.isEmpty() || name == "." || name == "..") return null
        val dirPath = directory.canonicalPath
        val file = File(directory, name)
        if (!file.isFile) return null
        if (!file.canonicalPath.startsWith(dirPath)) return null
        return file
    }

    private fun header(status: Int, type: String, length: Long, contentRange: String?): String {
        val statusText = when (status) {
            200 -> "OK"
            206 -> "Partial Content"
            404 -> "Not Found"
            416 -> "Range Not Satisfiable"
            else -> "OK"
        }
        return buildString {
            append("HTTP/1.1 ").append(status).append(' ').append(statusText).append("\r\n")
            append("Content-Type: ").append(type).append("\r\n")
            append("Content-Length: ").append(length).append("\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (contentRange != null) append("Content-Range: ").append(contentRange).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
    }

    private fun contentType(file: File): String = MediaMime.fromExtension(file.extension)

    private fun copyUpTo(input: InputStream, output: OutputStream, count: Long) {
        val buffer = ByteArray(BUFFER_BYTES)
        var remaining = count
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read == -1) break
            output.write(buffer, 0, read)
            remaining -= read
        }
        output.flush()
    }

    private companion object {
        const val DEFAULT_PORT = 8899
        const val TIMEOUT_MS = 20_000
        const val BUFFER_BYTES = 64 * 1024
    }
}
