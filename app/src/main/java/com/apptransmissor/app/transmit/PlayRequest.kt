package com.apptransmissor.app.transmit

/** Pedido de transmissão (URL + timestamp + idiomas). */
data class PlayRequest(
    val url: String,
    val mimeType: String,
    val title: String?,
    val positionMs: Long,
    val audioLanguage: String?,
    val subtitleLanguage: String?,
    val qualityHeight: Int?
)
