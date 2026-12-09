package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.util.Formatters
import com.apptransmissor.app.media.download.DownloadRequest
import com.apptransmissor.app.transmit.DiscoveredDevice
import com.apptransmissor.app.transmit.DeviceType
import com.apptransmissor.app.transmit.PlayRequest
import com.apptransmissor.app.transmit.TransmitSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Como o vídeo chega à TV. */
enum class TransmitMode {
    /** A TV baixa direto da URL da fonte. */
    DIRECT,

    /** O celular baixa o arquivo e serve para a TV em `http://<ip>:8899/...`. */
    DOWNLOAD
}

/**
 * Lista os dispositivos da rede e, ao escolher um, transmite.
 *
 * No modo [TransmitMode.DIRECT] usa [directRequest]; no modo
 * [TransmitMode.DOWNLOAD] baixa o arquivo no celular (mostrando o progresso) e
 * transmite o arquivo local.
 */
@Composable
fun TransmitPickerDialog(
    devicesFlow: StateFlow<List<DiscoveredDevice>>?,
    mode: TransmitMode,
    directRequest: PlayRequest?,
    downloadRequest: DownloadRequest?,
    onDismiss: () -> Unit,
    onWillTransmit: (DiscoveredDevice) -> Unit = {},
    /**
     * Arquivos que estão no celular (upload/baixar e transmitir) só podem ir pela
     * rede local: o receptor do Google Cast não alcança o servidor do celular.
     */
    allowCast: Boolean = true
) {
    val context = LocalContext.current
    val transmitter = ServiceLocator.transmitter
    val scope = rememberCoroutineScope()
    val allDevices by (devicesFlow ?: remember { MutableStateFlow(emptyList<DiscoveredDevice>()) })
        .collectAsStateWithLifecycle()
    val devices = if (allowCast) allDevices else allDevices.filter { it.type == DeviceType.LOCAL }

    var progress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transmitir_titulo)) },
        text = {
            Column {
                if (devices.isEmpty()) {
                    Text(
                        stringResource(
                            if (!allowCast && allDevices.isNotEmpty()) {
                                R.string.transmitir_precisa_app_tv
                            } else {
                                R.string.transmitir_nenhum
                            }
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.transmitir_ip_dica),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    devices.forEach { device ->
                        TextButton(onClick = {
                            scope.launch {
                                status = null
                                onWillTransmit(device)
                                val result = when (mode) {
                                    TransmitMode.DIRECT -> {
                                        val request = directRequest
                                            ?: return@launch
                                        TransmitSender.sendDirect(transmitter, device, request)
                                    }
                                    TransmitMode.DOWNLOAD -> {
                                        val download = downloadRequest
                                            ?: return@launch
                                        TransmitSender.downloadAndSend(
                                            context = context,
                                            transmitter = transmitter,
                                            device = device,
                                            download = download
                                        ) { bytes, total -> progress = bytes to total }
                                    }
                                }
                                progress = null
                                status = result.fold(
                                    onSuccess = {
                                        context.getString(R.string.transmitindo_em, device.name)
                                    },
                                    onFailure = {
                                        context.getString(R.string.transmitir_falha, it.message ?: "")
                                    }
                                )
                            }
                        }) {
                            Text("${device.name} • ${device.subtitle}")
                        }
                    }
                }

                progress?.let { (bytes, total) ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(
                            R.string.baixando_progresso,
                            Formatters.bytes(bytes),
                            Formatters.bytes(total)
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                status?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fechar)) }
        }
    )
}
