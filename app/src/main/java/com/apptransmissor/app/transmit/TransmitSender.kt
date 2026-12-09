package com.apptransmissor.app.transmit

import android.content.Context
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.media.download.DownloadRequest
import com.apptransmissor.app.media.download.MediaDownloader

/**
 * Executa o envio de uma reprodução para a TV de duas formas:
 *
 *  - **direta** — a TV baixa da URL original (1080p/4K), como manda a regra do app;
 *  - **baixando** — o celular baixa o arquivo (MP4, sem transcodificar, limite de 5
 *    horas) e serve para a TV em `http://<ip-do-celular>:8899/<arquivo>`.
 */
object TransmitSender {

    /** Envia a URL da fonte para a TV. */
    suspend fun sendDirect(
        transmitter: Transmitter?,
        device: DiscoveredDevice,
        request: PlayRequest
    ): Result<Unit> {
        if (transmitter == null) return Result.failure(IllegalStateException("Transmissor indisponível"))
        return transmitter.send(device, request)
    }

    /**
     * Baixa o vídeo no celular e transmite o arquivo local para a TV.
     *
     * A TV reproduce o arquivo exatamente como foi baixado — nada de transcodificação
     * ou redução de qualidade.
     */
    suspend fun downloadAndSend(
        context: Context,
        transmitter: Transmitter?,
        device: DiscoveredDevice,
        download: DownloadRequest,
        onProgress: (bytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<Unit> {
        if (transmitter == null) return Result.failure(IllegalStateException("Transmissor indisponível"))

        val file = MediaDownloader(context.applicationContext)
            .download(download, onProgress)
            .getOrElse { return Result.failure(it) }

        val url = ServiceLocator.localMediaUrl(file.name)
            ?: return Result.failure(
                IllegalStateException("Não foi possível resolver o IP do celular na rede")
            )

        return transmitter.send(
            device,
            PlayRequest(
                url = url,
                mimeType = MediaMime.fromExtension(file.extension),
                title = download.title,
                positionMs = 0L,
                audioLanguage = null,
                subtitleLanguage = null,
                qualityHeight = null
            )
        )
    }
}
