package com.apptransmissor.app.ui.phone

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.cast.CastTransport
import com.apptransmissor.app.core.util.Formatters
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.media.download.DownloadRequest
import com.apptransmissor.app.media.local.LocalFileUploader
import com.apptransmissor.app.playback.PlaybackState
import com.apptransmissor.app.playback.VideoQuality
import com.apptransmissor.app.transmit.CastConstants
import com.apptransmissor.app.transmit.DiscoveredDevice
import com.apptransmissor.app.transmit.PlayRequest
import com.apptransmissor.app.transmit.protocol.RemoteCommand
import com.apptransmissor.app.transmit.protocol.RemoteEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Tela de transmissão/controle remoto.
 *
 * Conecta à TV e transforma o celular em um controle remoto sincronizado:
 * Play/Pause, ±10s, volume, qualidade e próximo episódio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneCastScreen() {
    val context = LocalContext.current
    val transmitter = ServiceLocator.transmitter
    val devicesFlow = transmitter?.devices
    val devices by (devicesFlow ?: remember { MutableStateFlow(emptyList<DiscoveredDevice>()) })
        .collectAsStateWithLifecycle()

    val castTransport = remember { CastTransport(context.applicationContext) }

    var connectedDevice by remember { mutableStateOf(ServiceLocator.remoteDevice) }
    var client by remember { mutableStateOf<com.apptransmissor.app.transmit.client.LocalRemoteClient?>(null) }
    var tvState by remember { mutableStateOf<PlaybackState?>(null) }
    var manualIp by remember { mutableStateOf("") }
    var showTransmit by remember { mutableStateOf(false) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingUrl by remember { mutableStateOf<String?>(null) }
    var uploadStatus by remember { mutableStateOf<String?>(null) }
    var uploadInfo by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    /** Requisições que a TV fez ao servidor do celular (para saber se ela baixou). */
    var sentBaseline by remember { mutableStateOf<Int?>(null) }

    val scope = rememberCoroutineScope()
    val uploader = remember { LocalFileUploader(context.applicationContext) }
    val localServer = ServiceLocator.localMediaServer
    val servedRequests by (localServer?.requests ?: remember { MutableStateFlow(0) })
        .collectAsStateWithLifecycle()

    // "Upload": escolhe um vídeo que já está no celular e transmite para a TV.
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            uploading = true
            uploadStatus = null
            uploadInfo = null
            sentBaseline = null
            uploader.import(uri).fold(
                onSuccess = { file ->
                    val url = ServiceLocator.localMediaUrl(file.name)
                    when {
                        url == null -> {
                            pendingFile = null
                            pendingUrl = null
                            uploadStatus = context.getString(R.string.upload_sem_ip)
                        }
                        !ServiceLocator.probeLocalMedia(file.name) -> {
                            pendingFile = null
                            pendingUrl = null
                            uploadStatus = context.getString(R.string.upload_falha_servidor)
                        }
                        else -> {
                            pendingFile = file
                            pendingUrl = url
                            uploadInfo = context.getString(R.string.upload_pronto, url)
                        }
                    }
                },
                onFailure = { uploadStatus = it.message }
            )
            uploading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { client?.close() }
    }

    val item = ServiceLocator.remoteItem
    val episode = ServiceLocator.remoteEpisode
    val nextEpisode = item?.let { CatalogRepository.nextEpisode(it, episode?.id) }

    fun send(command: RemoteCommand) {
        val device = connectedDevice ?: return
        if (device.type == com.apptransmissor.app.transmit.DeviceType.LOCAL) {
            client?.sendCommand(command)
        } else {
            when (command) {
                is RemoteCommand.Play -> Unit
                is RemoteCommand.Pause -> castTransport.pause()
                is RemoteCommand.Resume -> castTransport.play()
                is RemoteCommand.Seek -> castTransport.seekTo(command.positionMs)
                is RemoteCommand.SetVolume -> castTransport.setVolume(command.volume.toDouble())
                else -> Unit
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_transmitir)) }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("video/*")) },
                    enabled = !uploading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.upload_video))
                }
                uploadInfo?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                uploadStatus?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                sentBaseline?.let { baseline ->
                    val fetched = servedRequests > baseline
                    Text(
                        text = stringResource(
                            if (fetched) R.string.upload_tv_baixou
                            else R.string.upload_tv_nao_baixou
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (fetched) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    label = { Text(stringResource(R.string.transmitir_ip_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val clean = manualIp.trim()
                            .removePrefix("ws://")
                            .removePrefix("http://")
                            .substringBefore('/')
                        val host = clean.substringBefore(':')
                        val port = clean.substringAfter(':', "").toIntOrNull()
                            ?: CastConstants.LOCAL_PORT
                        if (host.isNotBlank()) {
                            transmitter?.discovery?.addManualDevice(host, port)
                            manualIp = ""
                        }
                    },
                    enabled = manualIp.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.transmitir_ip_adicionar))
                }
            }

            val current = ServiceLocator.remoteItem
            if (current != null) {
                item {
                    Button(
                        onClick = { showTransmit = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Cast, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.transmitir_agora, current.title))
                    }
                }
            }

            if (connectedDevice == null) {
                item {
                    Text(
                        stringResource(R.string.transmitir_procurando),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (devices.isEmpty()) {
                    item {
                        Text(stringResource(R.string.transmitir_nenhum))
                    }
                }
                items(devices, key = { it.id }) { device ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(device.name, style = MaterialTheme.typography.titleMedium)
                            Text(device.subtitle, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                connectedDevice = device
                                if (device.type == com.apptransmissor.app.transmit.DeviceType.LOCAL) {
                                    val ws = transmitter?.connectRemote(device) { event ->
                                        if (event is RemoteEvent.State) {
                                            tvState = PlaybackState(
                                                isPlaying = event.isPlaying,
                                                positionMs = event.positionMs,
                                                durationMs = event.durationMs,
                                                bufferedMs = event.bufferedMs,
                                                volume = event.volume,
                                                title = event.title
                                            )
                                        }
                                    }
                                    client = ws
                                } else {
                                    transmitter?.selectCastRoute(device)
                                }
                            }) {
                                Icon(Icons.Filled.Cast, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Conectar")
                            }
                        }
                    }
                }
            } else {
                val device = connectedDevice!!
                item {
                    Text(
                        text = tvState?.title ?: item?.title ?: episode?.title ?: device.name,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                item {
                    val duration = (tvState?.durationMs ?: 0L).coerceAtLeast(1L)
                    Slider(
                        value = (tvState?.positionMs ?: 0L).toFloat(),
                        onValueChange = { send(RemoteCommand.Seek(it.toLong())) },
                        valueRange = 0f..duration.toFloat()
                    )
                    Text(
                        text = "${Formatters.msToTime(tvState?.positionMs ?: 0L)} / " +
                            Formatters.msToTime(tvState?.durationMs ?: 0L)
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { send(RemoteCommand.Seek((tvState?.positionMs ?: 0L) - 10_000L)) }) {
                            Icon(Icons.Filled.Replay10, contentDescription = stringResource(R.string.voltar_10))
                        }
                        IconButton(onClick = {
                            if (tvState?.isPlaying == true) send(RemoteCommand.Pause(tvState?.positionMs ?: 0L))
                            else send(RemoteCommand.Resume(tvState?.positionMs ?: 0L))
                        }) {
                            Icon(
                                imageVector = if (tvState?.isPlaying == true) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.play_pause)
                            )
                        }
                        IconButton(onClick = { send(RemoteCommand.Seek((tvState?.positionMs ?: 0L) + 10_000L)) }) {
                            Icon(Icons.Filled.Forward10, contentDescription = stringResource(R.string.avancar_10))
                        }
                    }
                }

                item {
                    Text(stringResource(R.string.audio), style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = tvState?.volume ?: 1f,
                        onValueChange = { send(RemoteCommand.SetVolume(it)) },
                        valueRange = 0f..1f
                    )
                }

                if (device.type == com.apptransmissor.app.transmit.DeviceType.LOCAL) {
                    item {
                        Text(stringResource(R.string.qualidade), style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VideoQuality.entries.forEach { q ->
                                SuggestionChip(
                                    onClick = { send(RemoteCommand.SetQuality(q.height)) },
                                    label = { Text(q.label) }
                                )
                            }
                        }
                    }
                }

                if (nextEpisode != null) {
                    item {
                        OutlinedButton(onClick = {
                            send(
                                RemoteCommand.Next(
                                    url = nextEpisode.sources.firstOrNull()?.url,
                                    mimeType = nextEpisode.sources.firstOrNull()?.mimeType,
                                    title = nextEpisode.title
                                )
                            )
                        }) {
                            Icon(Icons.Filled.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.proximo_episodio) + ": ${nextEpisode.title}")
                        }
                    }
                }

                item {
                    OutlinedButton(onClick = {
                        client?.close()
                        client = null
                        connectedDevice = null
                        tvState = null
                    }) {
                        Text("Desconectar")
                    }
                }
            }
        }

        val localFile = pendingFile
        val localUrl = pendingUrl
        if (showTransmit && localFile != null && localUrl != null) {
            // Upload do celular: transmite o arquivo local já copiado para a pasta da TV.
            TransmitPickerDialog(
                devicesFlow = transmitter?.devices,
                mode = TransmitMode.DIRECT,
                allowCast = false,
                directRequest = PlayRequest(
                    url = localUrl,
                    mimeType = MediaMime.fromExtension(localFile.extension),
                    title = localFile.nameWithoutExtension,
                    positionMs = 0L,
                    audioLanguage = null,
                    subtitleLanguage = null,
                    qualityHeight = null
                ),
                downloadRequest = null,
                onWillTransmit = { sentBaseline = servedRequests },
                onDismiss = {
                    showTransmit = false
                    pendingFile = null
                    pendingUrl = null
                }
            )
        } else if (showTransmit) {
            val remoteItem = ServiceLocator.remoteItem
            val remoteEpisode = ServiceLocator.remoteEpisode
            val source = remoteItem?.sources?.firstOrNull()
                ?: remoteEpisode?.sources?.firstOrNull()
                ?: remoteItem?.episodes?.firstOrNull()?.sources?.firstOrNull()
            TransmitPickerDialog(
                devicesFlow = transmitter?.devices,
                mode = TransmitMode.DIRECT,
                directRequest = if (source != null) {
                    PlayRequest(
                        url = source.url,
                        mimeType = source.mimeType,
                        title = remoteEpisode?.title ?: remoteItem?.title,
                        positionMs = tvState?.positionMs ?: 0L,
                        audioLanguage = null,
                        subtitleLanguage = null,
                        qualityHeight = null
                    )
                } else {
                    null
                },
                downloadRequest = source?.let {
                    DownloadRequest(
                        source = it,
                        title = remoteEpisode?.title ?: remoteItem?.title ?: "video",
                        expectedDurationMs = remoteEpisode?.durationMs ?: remoteItem?.durationMs ?: 0L
                    )
                },
                onDismiss = { showTransmit = false }
            )
        }
    }
}
