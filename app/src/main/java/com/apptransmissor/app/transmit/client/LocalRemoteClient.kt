package com.apptransmissor.app.transmit.client

import com.apptransmissor.app.transmit.protocol.MessageCodec
import com.apptransmissor.app.transmit.protocol.RemoteCommand
import com.apptransmissor.app.transmit.protocol.RemoteEvent
import org.java_websocket.client.WebSocketClient
import org.java_websocket.handshake.ServerHandshake
import java.net.URI

/** Cliente WebSocket do celular: envia comandos e recebe o estado da TV. */
class LocalRemoteClient(serverUri: URI) : WebSocketClient(serverUri) {

    var onOpen: (() -> Unit)? = null
    var onClose: ((code: Int, reason: String) -> Unit)? = null
    var onEvent: ((RemoteEvent) -> Unit)? = null
    var onErrorEvent: ((Throwable) -> Unit)? = null

    override fun onOpen(handshake: ServerHandshake) {
        onOpen?.invoke()
    }

    override fun onMessage(message: String) {
        MessageCodec.decodeEvent(message)?.let { onEvent?.invoke(it) }
    }

    override fun onClose(code: Int, reason: String, remote: Boolean) {
        onClose?.invoke(code, reason)
    }

    override fun onError(ex: Exception) {
        onErrorEvent?.invoke(ex)
    }

    fun sendCommand(command: RemoteCommand) {
        send(MessageCodec.encodeCommand(command))
    }
}
