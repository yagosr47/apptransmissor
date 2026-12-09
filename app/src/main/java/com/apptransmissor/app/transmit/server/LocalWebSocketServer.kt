package com.apptransmissor.app.transmit.server

import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Receptor leve que roda na TV.
 *
 * Escuta em ws://0.0.0.0:8888 e recebe apenas comandos JSON (URL + timestamp +
 * idioma de áudio + legenda). A TV faz o download e a reprodução direto da fonte.
 */
class LocalWebSocketServer(
    port: Int,
    private val onCommand: (String) -> Unit
) : WebSocketServer(InetSocketAddress(port)) {

    private val clients = CopyOnWriteArraySet<WebSocket>()

    init {
        isReuseAddr = true
    }

    override fun onOpen(conn: WebSocket, handshake: ClientHandshake) {
        clients.add(conn)
    }

    override fun onClose(conn: WebSocket, code: Int, reason: String, remote: Boolean) {
        clients.remove(conn)
    }

    override fun onMessage(conn: WebSocket, message: String) {
        onCommand(message)
    }

    override fun onError(conn: WebSocket?, ex: Exception) {
        android.util.Log.w("TvReceiver", "WebSocket error: ${ex.message}")
    }

    override fun onStart() {
        android.util.Log.i("TvReceiver", "Receptor WebSocket ativo na porta $port")
    }

    override fun broadcast(message: String) {
        clients.forEach { client -> runCatching { client.send(message) } }
    }

    fun clientCount(): Int = clients.size
}
