package com.apptransmissor.app.ui.phone

import android.app.Activity
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.util.Formatters
import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.data.model.VideoSource
import com.apptransmissor.app.data.repository.MediaRepository
import com.apptransmissor.app.playback.AudioOption
import com.apptransmissor.app.playback.ExoPlayerPlaybackController
import com.apptransmissor.app.playback.MediaSpec
import com.apptransmissor.app.playback.SubtitleOption
import com.apptransmissor.app.playback.VideoQuality
import com.apptransmissor.app.transmit.DiscoveredDevice
import com.apptransmissor.app.transmit.PlayRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Player do celular.
 *  - Media3/ExoPlayer (HLS/DASH/MP4) com 1080p/4K;
 *  - rotaciona automaticamente para landscape ao abrir;
 *  - seletor de qualidade, áudio e legendas;
 *  - botão Transmitir: envia apenas URL + timestamp + idiomas para a TV.
 */
@Composable
fun PhonePlayerScreen(
    mediaId: String,
    episodeId: String?,
    sourceIndex: Int,
    onBack: () -> Unit,
    onPlayNextEpisode: (String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val item: MediaItem? = remember(mediaId) { MediaRepository.findById(mediaId) }
    val episode: Episode? = remember(item, episodeId) {
        item?.episodes?.firstOrNull { it.id == episodeId }
    }
    val currentSource: VideoSource? = remember(item, episode, sourceIndex) {
        episode?.sources?.getOrNull(sourceIndex)
            ?: episode?.sources?.firstOrNull()
            ?: item?.sources?.getOrNull(sourceIndex)
            ?: item?.sources?.firstOrNull()
    }

    val controller = remember { ExoPlayerPlaybackController(appContext) }
    val state by controller.state.collectAsStateWithLifecycle()
    val audioOptions by controller.audioOptions.collectAsStateWithLifecycle()
    val subtitleOptions by controller.subtitleOptions.collectAsStateWithLifecycle()

    var quality by remember { mutableStateOf(VideoQuality.AUTO) }
    var audioLanguage by remember { mutableStateOf<String?>(null) }
    var subtitleLanguage by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showDevices by remember { mutableStateOf(false) }

    // Rotação automática ao abrir o player.
    DisposableEffect(Unit) {
        val original = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation =
                original ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Prepara a mídia.
    DisposableEffect(item?.id, episode?.id, sourceIndex) {
        val source = currentSource
        if (source != null) {
            val spec = MediaSpec(
                url = source.url,
                mimeType = source.mimeType,
                title = episode?.title ?: item?.title,
                subtitles = episode?.subtitles ?: item?.subtitles.orEmpty()
            )
            controller.play(spec)
        }
        onDispose { controller.release() }
    }

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { view -> view.player = controller.player },
            modifier = Modifier.fillMaxSize()
        )

        // Barra superior
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color(0x66000000))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode?.title ?: item?.title.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${Formatters.msToTime(state.positionMs)} / ${Formatters.msToTime(state.durationMs)}",
                    color = Color(0xFFCCCCCC),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            IconButton(onClick = { showDevices = true }) {
                Icon(Icons.Filled.Cast, contentDescription = "Transmitir", tint = Color.White)
            }
            IconButton(onClick = { showSettings = !showSettings }) {
                Icon(Icons.Filled.Tune, contentDescription = "Ajustes", tint = Color.White)
            }
        }

        // Controles rápidos (play/pause e ±10s)
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .background(Color(0x44000000))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.seekBy(-10_000L) }) {
                Icon(Icons.Filled.Replay10, contentDescription = "Voltar 10 s", tint = Color.White)
            }
            IconButton(onClick = { controller.togglePlayPause() }) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "Play / Pause",
                    tint = Color.White
                )
            }
            IconButton(onClick = { controller.seekBy(10_000L) }) {
                Icon(Icons.Filled.Forward10, contentDescription = "Avançar 10 s", tint = Color.White)
            }
        }

        if (showSettings) {
            PlayerSettingsPanel(
                modifier = Modifier.align(Alignment.BottomCenter),
                quality = quality,
                onQuality = { quality = it; controller.setQuality(it) },
                audioOptions = audioOptions,
                audioLanguage = audioLanguage,
                onAudio = { audioLanguage = it; controller.setAudioLanguage(it) },
                subtitleOptions = subtitleOptions,
                subtitleLanguage = subtitleLanguage,
                onSubtitle = { subtitleLanguage = it; controller.setSubtitleLanguage(it) },
                nextEpisode = item?.let { MediaRepository.nextEpisode(it, episode?.id) },
                onNext = { next -> onPlayNextEpisode(next.id) }
            )
        }

        if (showDevices) {
            val transmitter = ServiceLocator.transmitter
            DevicePickerDialog(
                devicesFlow = transmitter?.devices,
                onDismiss = { showDevices = false },
                onSelected = { device ->
                    showDevices = false
                    val source = currentSource ?: return@DevicePickerDialog
                    // Guarda a sessão para o controle remoto.
                    ServiceLocator.remoteItem = item
                    ServiceLocator.remoteEpisode = episode
                    ServiceLocator.remoteDevice = device
                    val request = PlayRequest(
                        url = source.url,
                        mimeType = source.mimeType,
                        title = state.title ?: episode?.title ?: item?.title,
                        positionMs = state.positionMs,
                        audioLanguage = audioLanguage,
                        subtitleLanguage = subtitleLanguage,
                        qualityHeight = quality.height
                    )
                    scope.launch {
                        val result = transmitter?.send(device, request)
                        val message = if (result?.isSuccess == true) {
                            "Transmitindo em ${device.name}"
                        } else {
                            "Falha: ${result?.exceptionOrNull()?.message ?: "dispositivo indisponível"}"
                        }
                        Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSettingsPanel(
    modifier: Modifier,
    quality: VideoQuality,
    onQuality: (VideoQuality) -> Unit,
    audioOptions: List<AudioOption>,
    audioLanguage: String?,
    onAudio: (String?) -> Unit,
    subtitleOptions: List<SubtitleOption>,
    subtitleLanguage: String?,
    onSubtitle: (String?) -> Unit,
    nextEpisode: Episode?,
    onNext: (Episode) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
            .height(260.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Qualidade", style = MaterialTheme.typography.titleSmall)
        ChoiceRow(
            options = VideoQuality.entries.map { it.label },
            selected = quality.label,
            onSelect = { label ->
                VideoQuality.entries.firstOrNull { it.label == label }?.let(onQuality)
            }
        )

        Spacer(Modifier.height(12.dp))
        Text("Áudio", style = MaterialTheme.typography.titleSmall)
        ChoiceRow(
            options = listOf("Padrão") + audioOptions.map { it.label },
            selected = audioLanguage ?: "Padrão",
            onSelect = { label ->
                onAudio(audioOptions.firstOrNull { it.label == label }?.language)
            }
        )

        Spacer(Modifier.height(12.dp))
        Text("Legenda", style = MaterialTheme.typography.titleSmall)
        ChoiceRow(
            options = listOf("Desligada") + subtitleOptions.map { it.label },
            selected = subtitleLanguage ?: "Desligada",
            onSelect = { label ->
                onSubtitle(subtitleOptions.firstOrNull { it.label == label }?.language)
            }
        )

        if (nextEpisode != null) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { onNext(nextEpisode) }) {
                Icon(Icons.Filled.SkipNext, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Próximo: ${nextEpisode.title}")
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options) { option ->
            SuggestionChip(
                onClick = { onSelect(option) },
                label = { Text(option) },
                icon = if (option == selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null) }
                } else null
            )
        }
    }
}

@Composable
private fun DevicePickerDialog(
    devicesFlow: kotlinx.coroutines.flow.StateFlow<List<DiscoveredDevice>>?,
    onDismiss: () -> Unit,
    onSelected: (DiscoveredDevice) -> Unit
) {
    val flow = devicesFlow ?: remember { MutableStateFlow(emptyList()) }
    val devices by flow.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transmitir para TV") },
        text = {
            if (devices.isEmpty()) {
                Text("Procurando dispositivos na rede… Abra o AppTransmissor na TV.")
            } else {
                Column {
                    devices.forEach { device ->
                        TextButton(onClick = { onSelected(device) }) {
                            Text("${device.name} • ${device.subtitle}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
