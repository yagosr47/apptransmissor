package com.apptransmissor.app.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.util.Formatters
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.playback.ExoPlayerPlaybackController
import com.apptransmissor.app.playback.MediaSpec
import com.apptransmissor.app.playback.VideoQuality

/**
 * Player da TV.
 *
 * Usa o mesmo controlador do receptor, portanto:
 *  - reprodução local (navegando na TV) e
 *  - reprodução remota (enviada pelo celular)
 * compartilham o mesmo ExoPlayer.
 */
@Composable
fun TvPlayerScreen(
    mediaId: String?,
    episodeId: String?,
    sourceIndex: Int,
    onBack: () -> Unit
) {
    val controller: ExoPlayerPlaybackController? =
        ServiceLocator.tvReceiver?.orchestrator?.controller

    if (controller == null) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Text(
                text = "Receptor não disponível",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    val state by controller.state.collectAsStateWithLifecycle()
    val audioOptions by controller.audioOptions.collectAsStateWithLifecycle()
    val subtitleOptions by controller.subtitleOptions.collectAsStateWithLifecycle()

    val item = remember(mediaId) { mediaId?.let { CatalogRepository.findById(it) } }
    val episode = remember(item, episodeId) {
        item?.episodes?.firstOrNull { it.id == episodeId }
    }

    var quality by remember { mutableStateOf(VideoQuality.AUTO) }
    var audioIndex by remember { mutableStateOf(-1) }
    var subtitleIndex by remember { mutableStateOf(-1) }
    val playPauseFocus = remember { FocusRequester() }
    val cursor = LocalTvCursorController.current

    // Prepara a mídia local (no modo remoto o receptor já iniciou a reprodução).
    DisposableEffect(mediaId, episodeId, sourceIndex) {
        if (mediaId != null) {
            val source = episode?.sources?.getOrNull(sourceIndex)
                ?: item?.sources?.getOrNull(sourceIndex)
                ?: item?.sources?.firstOrNull()
            if (source != null) {
                controller.play(
                    MediaSpec(
                        url = source.url,
                        mimeType = source.mimeType,
                        title = episode?.title ?: item?.title,
                        subtitles = episode?.subtitles ?: item?.subtitles.orEmpty()
                    )
                )
            }
        }
        // Não libera o controller: ele é compartilhado com o receptor.
        onDispose { }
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
                    // A UI da TV desenha os próprios controles (botões + cursor).
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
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
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onBack,
                modifier = cursor?.let { c ->
                    Modifier.tvCursorTarget(c) { onBack() }.tvFocus()
                } ?: Modifier.tvFocus()
            ) { Text("Voltar") }
            Spacer(Modifier.width(16.dp))
            Text(
                text = state.title ?: item?.title.orEmpty(),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Se a fonte falhar (URL inacessível, mimeType errado etc.), mostra o erro
        // em vez de deixar só a tela preta.
        state.error?.let { message ->
            Text(
                text = stringResource(R.string.erro_reproducao, message),
                color = Color(0xFFFF6B6B),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xAA000000))
                    .padding(24.dp)
            )
        }

        // Controles com D-Pad
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0x88000000))
                .padding(16.dp)
        ) {
            Text(
                text = "${Formatters.msToTime(state.positionMs)} / ${Formatters.msToTime(state.durationMs)}",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { controller.seekBy(-10_000L) },
                    modifier = cursor?.let { c ->
                        Modifier.tvCursorTarget(c) { controller.seekBy(-10_000L) }.tvFocus()
                    } ?: Modifier.tvFocus()
                ) { Text("-10s") }

                Button(
                    onClick = { controller.togglePlayPause() },
                    modifier = cursor?.let { c ->
                        Modifier
                            .tvCursorTarget(c, playPauseFocus) { controller.togglePlayPause() }
                            .tvFocus()
                    } ?: Modifier
                        .focusRequester(playPauseFocus)
                        .tvFocus()
                ) { Text(if (state.isPlaying) "Pausar" else "Reproduzir") }

                Button(
                    onClick = { controller.seekBy(10_000L) },
                    modifier = cursor?.let { c ->
                        Modifier.tvCursorTarget(c) { controller.seekBy(10_000L) }.tvFocus()
                    } ?: Modifier.tvFocus()
                ) { Text("+10s") }

                Button(
                    onClick = {
                        quality = quality.next()
                        controller.setQuality(quality)
                    },
                    modifier = cursor?.let { c ->
                        Modifier.tvCursorTarget(c) {
                            quality = quality.next()
                            controller.setQuality(quality)
                        }.tvFocus()
                    } ?: Modifier.tvFocus()
                ) { Text("Qualidade: ${quality.label}") }

                Button(
                    onClick = {
                        audioIndex = if (audioIndex + 1 >= audioOptions.size) -1 else audioIndex + 1
                        val language = audioOptions.getOrNull(audioIndex)?.language
                        controller.setAudioLanguage(language)
                    },
                    modifier = cursor?.let { c ->
                        Modifier.tvCursorTarget(c) {
                            audioIndex = if (audioIndex + 1 >= audioOptions.size) -1 else audioIndex + 1
                            val language = audioOptions.getOrNull(audioIndex)?.language
                            controller.setAudioLanguage(language)
                        }.tvFocus()
                    } ?: Modifier.tvFocus()
                ) {
                    Text(
                        "Áudio: " + (audioOptions.getOrNull(audioIndex)?.label ?: "Padrão")
                    )
                }

                Button(
                    onClick = {
                        subtitleIndex = if (subtitleIndex + 1 >= subtitleOptions.size) -1 else subtitleIndex + 1
                        val language = subtitleOptions.getOrNull(subtitleIndex)?.language
                        controller.setSubtitleLanguage(language)
                    },
                    modifier = cursor?.let { c ->
                        Modifier.tvCursorTarget(c) {
                            subtitleIndex = if (subtitleIndex + 1 >= subtitleOptions.size) -1 else subtitleIndex + 1
                            val language = subtitleOptions.getOrNull(subtitleIndex)?.language
                            controller.setSubtitleLanguage(language)
                        }.tvFocus()
                    } ?: Modifier.tvFocus()
                ) {
                    Text(
                        "Legenda: " + (subtitleOptions.getOrNull(subtitleIndex)?.label ?: "Desligada")
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) { runCatching { playPauseFocus.requestFocus() } }
}

private fun VideoQuality.next(): VideoQuality {
    val values = VideoQuality.entries
    return values[(ordinal + 1) % values.size]
}
