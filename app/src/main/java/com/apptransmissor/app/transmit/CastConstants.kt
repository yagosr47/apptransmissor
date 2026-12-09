package com.apptransmissor.app.transmit

object CastConstants {
    /**
     * ID do receiver Google Cast. O "Default Media Receiver" (CC1AD845) reproduz a
     * URL direta na TV. Para honrar positionMs/idioma de áudio/legenda, use um
     * receiver web customizado (hospedado por você) e coloque o ID aqui.
     */
    const val RECEIVER_APP_ID = "CC1AD845"

    const val NAMESPACE = "urn:x-cast:com.apptransmissor.app"

    /** Serviço NSD anunciado pela TV e descoberto pelo celular. */
    const val LOCAL_SERVICE_TYPE = "_apptransmissor._tcp."
    const val LOCAL_PORT = 8888

    /**
     * Porta do servidor HTTP que roda no **celular** para servir os vídeos baixados
     * para a TV (`http://<ip-do-celular>:8899/<arquivo>`).
     */
    const val LOCAL_MEDIA_PORT = 8899
}
