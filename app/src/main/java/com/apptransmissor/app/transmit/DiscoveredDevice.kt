package com.apptransmissor.app.transmit

/** Como o dispositivo foi descoberto. */
enum class DeviceType { CAST, LOCAL }

/**
 * Um dispositivo de destino na mesma rede Wi-Fi.
 *  - CAST:  Chromecast integrado da TV TCL (Google Cast SDK / MediaRouter);
 *  - LOCAL: o app aberto na TV, anunciado via NSD e contatado por WebSocket.
 */
data class DiscoveredDevice(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val type: DeviceType,
    val isTv: Boolean = true
) {
    val subtitle: String
        get() = when (type) {
            DeviceType.CAST -> "Google Cast"
            DeviceType.LOCAL -> "TV (rede local)"
        }
}
