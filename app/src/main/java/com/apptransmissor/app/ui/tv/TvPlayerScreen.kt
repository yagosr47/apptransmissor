package com.apptransmissor.app.ui.tv

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.TvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import com.apptransmissor.app.core.util.Formatters
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.playback.ExoPlayerPlaybackController
import com.apptransmissor.app.playback.MediaSpec
import com.apptransmissor.app.playback.VideoQuality
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Player da TV.
 *
 * A superfície de vídeo é o `PlayerView` do Media3 e a interface (barra superior,
 * barra de progresso e comandos) é desenhada por cima, em Compose.
 *
 * Comportamento:
 *  - os controles aparecem ao abrir e **se escondem sozinhos após 4 s** sem uso;
 *    qualquer movimento do cursor (D-pad) ou clique os faz voltar;
 *  - a barra de progresso escolhe o tempo com ←/→ **sem alterar a reprodução**;
 *    o tempo só é aplicado ao apertar OK (Enter), e enquanto isso uma **prévia**
 *    da cena daquele instante é exibida;
 *  - sair do player (Voltar) ou do app **para a reprodução, inclusive o som**.
 */
@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    mediaId: String?,
    episodeId: String?,
    sourceIndex: Int,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val controller: ExoPlayerPlaybackController? =
        ServiceLocator.tvReceiver?.orchestrator?.controller

    if (controller == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Text(
                text = stringResource(R.string.erro_reproducao, "Receptor não disponível"),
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

    val cursor = LocalTvCursorController.current

    val playerView = remember {
        PlayerView(context).apply {
            // A UI da TV desenha os próprios controles (barra + botões + cursor).
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            // Mostra o "carregando" enquanto o ExoPlayer tenta abrir a fonte.
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }
    LaunchedEffect(controller) { playerView.player = controller.player }

    var quality by remember { mutableStateOf(VideoQuality.AUTO) }
    var audioIndex by remember { mutableStateOf(-1) }
    var subtitleIndex by remember { mutableStateOf(-1) }
    val playPauseFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }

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
        onDispose { }
    }

    // Sair do player (Voltar): para o vídeo e o som. Fica em um efeito separado
    // para não disparar quando a tela troca de mídia (ex.: celular envia outra).
    DisposableEffect(Unit) {
        onDispose { controller.stop() }
    }

    // ------------------------------------------------------------- auto-hide
    var chromeVisible by remember { mutableStateOf(true) }
    var activityTick by remember { mutableIntStateOf(0) }
    var progressFocused by remember { mutableStateOf(false) }
    var pendingPositionMs by remember { mutableStateOf<Long?>(null) }

    // Qualquer tecla/clique do controle revela os controles e reinicia o timer.
    DisposableEffect(cursor) {
        cursor?.onUserActivity = { activityTick++ }
        onDispose { cursor?.onUserActivity = null }
    }

    LaunchedEffect(activityTick, progressFocused) {
        // Enquanto a barra de progresso está em uso, os controles ficam visíveis.
        if (progressFocused) return@LaunchedEffect
        chromeVisible = true
        delay(4_000)
        chromeVisible = false
    }

    // Se escondeu, cancela qualquer ajuste de seek pendente.
    LaunchedEffect(chromeVisible) {
        if (!chromeVisible) {
            pendingPositionMs = null
            progressFocused = false
        }
    }

    // Se a mídia não abrir em alguns segundos, avisa — nunca deixar só o preto.
    var stalled by remember { mutableStateOf(false) }
    LaunchedEffect(state.durationMs, state.error, state.isPlaying) {
        if (state.error != null || state.durationMs > 0L || state.isPlaying) {
            stalled = false
            return@LaunchedEffect
        }
        stalled = false
        delay(12_000)
        stalled = true
    }

    // ------------------------------------------------------- prévia de frame
    // Um segundo player (mudo) mostra a cena do instante escolhido, sem tocar
    // na reprodução. Só existe enquanto a barra de progresso está em uso.
    var previewPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    LaunchedEffect(progressFocused) {
        if (progressFocused) {
            if (previewPlayer == null) {
                val mediaItem = controller.player.currentMediaItem
                if (mediaItem != null) {
                    val preview = ExoPlayer.Builder(context).build().apply {
                        volume = 0f
                        playWhenReady = false
                        setMediaItem(mediaItem, pendingPositionMs ?: state.positionMs)
                        prepare()
                    }
                    previewPlayer = preview
                }
            }
        } else {
            previewPlayer?.release()
            previewPlayer = null
        }
    }

    LaunchedEffect(pendingPositionMs, progressFocused) {
        val preview = previewPlayer
        val target = pendingPositionMs
        if (progressFocused && preview != null && target != null) {
            delay(200)
            preview.seekTo(target)
        }
    }

    // Voltar: primeiro cancela um ajuste pendente; depois sai do player.
    BackHandler(enabled = pendingPositionMs != null) {
        pendingPositionMs = null
        progressFocused = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { playerView },
            modifier = Modifier.fillMaxSize()
        )

        if (chromeVisible) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ------------------------------------------------ topo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xCC000000), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvCommandButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = stringResource(R.string.tv_voltar),
                        controller = cursor,
                        onClick = onBack,
                        focusRequester = backFocus
                    )
                    Spacer(Modifier.width(20.dp))
                    Column {
                        Text(
                            text = item?.title ?: state.title.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        episode?.let {
                            Text(
                                text = "${it.number}. ${it.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFB9B9B9)
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // --------------------------------------------- comandos
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xE6000000))
                            )
                        )
                        .padding(horizontal = 28.dp, vertical = 14.dp)
                ) {
                    if (progressFocused && previewPlayer != null) {
                        AndroidView(
                            factory = { ctx ->
                                runCatching {
                                    LayoutInflater.from(ctx)
                                        .inflate(R.layout.tv_preview_player, null) as PlayerView
                                }.getOrElse { ctx.newPreviewPlayer() }
                            },
                            update = { view -> view.player = previewPlayer },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                        )
                        Text(
                            text = stringResource(R.string.tv_seek_preview),
                            color = Color(0xFFFFC107),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    val durationMs = state.durationMs.coerceAtLeast(0L)
                    val displayedMs = pendingPositionMs
                        ?: state.positionMs.coerceIn(0L, durationMs)

                    TvSeekBar(
                        positionMs = displayedMs,
                        durationMs = durationMs,
                        controller = cursor,
                        onFocusChanged = { focused ->
                            progressFocused = focused
                            if (focused) pendingPositionMs = state.positionMs
                        },
                        onStep = { direction ->
                            val total = durationMs.coerceAtLeast(1L)
                            pendingPositionMs = ((pendingPositionMs ?: state.positionMs) +
                                direction * SEEK_STEP_MS)
                                .coerceIn(0L, total)
                        },
                        onConfirm = {
                            pendingPositionMs?.let { controller.seekTo(it) }
                            pendingPositionMs = null
                        }
                    )

                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.msToTime(displayedMs),
                            color = Color.White,
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("/", color = Color(0xFF9A9A9A), fontSize = 16.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = Formatters.msToTime(durationMs),
                            color = Color(0xFFB9B9B9),
                            fontSize = 16.sp
                        )
                        if (pendingPositionMs != null) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.tv_seek_confirm_hint),
                                color = Color(0xFFFFC107),
                                fontSize = 14.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TvCommandButton(
                            icon = Icons.Filled.Replay10,
                            label = stringResource(R.string.tv_voltar_10),
                            controller = cursor,
                            onClick = { controller.seekBy(-10_000L) }
                        )

                        TvCommandButton(
                            icon = if (state.isPlaying) Icons.Filled.Pause
                            else Icons.Filled.PlayArrow,
                            label = stringResource(
                                if (state.isPlaying) R.string.tv_pause else R.string.tv_play
                            ),
                            controller = cursor,
                            onClick = { controller.togglePlayPause() },
                            focusRequester = playPauseFocus
                        )

                        TvCommandButton(
                            icon = Icons.Filled.Forward10,
                            label = stringResource(R.string.tv_avancar_10),
                            controller = cursor,
                            onClick = { controller.seekBy(10_000L) }
                        )

                        Spacer(Modifier.weight(1f))

                        TvCommandButton(
                            icon = Icons.Filled.HighQuality,
                            label = stringResource(R.string.tv_qualidade) + ": " +
                                Formatters.qualityLabel(quality.height),
                            controller = cursor,
                            onClick = {
                                quality = quality.next()
                                controller.setQuality(quality)
                            }
                        )

                        TvCommandButton(
                            icon = Icons.Filled.Audiotrack,
                            label = stringResource(R.string.tv_audio) + ": " +
                                (audioOptions.getOrNull(audioIndex)?.label
                                    ?: stringResource(R.string.tv_audio_padrao)),
                            controller = cursor,
                            onClick = {
                                audioIndex = if (audioIndex + 1 >= audioOptions.size) -1
                                else audioIndex + 1
                                controller.setAudioLanguage(
                                    audioOptions.getOrNull(audioIndex)?.language
                                )
                            }
                        )

                        TvCommandButton(
                            icon = Icons.Filled.ClosedCaption,
                            label = stringResource(R.string.tv_legenda) + ": " +
                                (subtitleOptions.getOrNull(subtitleIndex)?.label
                                    ?: stringResource(R.string.tv_legenda_desligada)),
                            controller = cursor,
                            onClick = {
                                subtitleIndex = if (subtitleIndex + 1 >= subtitleOptions.size) -1
                                else subtitleIndex + 1
                                controller.setSubtitleLanguage(
                                    subtitleOptions.getOrNull(subtitleIndex)?.language
                                )
                            }
                        )
                    }
                }
            }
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

        // Fonte ainda abrindo (ou travada): mostra o estado em vez do preto.
        if (state.error == null && stalled) {
            Text(
                text = stringResource(R.string.tv_carregando),
                color = Color(0xFFFFC107),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xAA000000))
                    .padding(24.dp)
            )
        }
    }

    // O botão de play/pause é o alvo inicial da tela.
    LaunchedEffect(Unit) { runCatching { playPauseFocus.requestFocus() } }
}

/** Passo da barra de progresso (10 s, igual aos botões ±10 s). */
private const val SEEK_STEP_MS = 10_000L

/** Fallback da prévia: PlayerView comum (SurfaceView) se o layout inflar falhar. */
private fun Context.newPreviewPlayer(): PlayerView =
    PlayerView(this).apply {
        useController = false
        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

/**
 * Barra de progresso da TV.
 *
 * ←/→ movem o indicador e o tempo exibido **sem** alterar a reprodução; OK
 * confirma o seek. A largura é medida em pixels para o indicador acompanhar o
 * cursor.
 */
@Composable
private fun TvSeekBar(
    positionMs: Long,
    durationMs: Long,
    controller: TvCursorController?,
    onFocusChanged: (Boolean) -> Unit,
    onStep: (Int) -> Unit,
    onConfirm: () -> Unit
) {
    val total = durationMs.coerceAtLeast(1L)
    val fraction = (positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    var widthPx by remember { mutableFloatStateOf(1f) }
    var focused by remember { mutableStateOf(false) }

    val trackColor = Color(0x66FFFFFF)
    val fillColor = Color(0xFFE53935)
    val knobColor = Color(0xFFFFC107)

    val interaction = if (controller != null) {
        Modifier
            .tvFocus(focusedScale = 1f, focusedBorderWidth = 2.dp)
            .tvCursorTarget(
                controller = controller,
                onHorizontalKey = onStep,
                onClick = onConfirm
            )
    } else {
        Modifier.tvFocus(focusedScale = 1f, focusedBorderWidth = 2.dp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .onGloballyPositioned {
                widthPx = it.size.width.toFloat().coerceAtLeast(1f)
            }
            .then(interaction)
            .focusable()
            .onFocusChanged {
                focused = it.isFocused
                onFocusChanged(it.isFocused)
            }
            .onKeyEvent { event: KeyEvent ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onStep(-1); true }
                    Key.DirectionRight -> { onStep(1); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { onConfirm(); true }
                    else -> false
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(fraction)
                .height(6.dp)
                .background(fillColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(4.dp)
                .background(trackColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val radiusPx = (if (focused) 20.dp else 12.dp).toPx() / 2f
                    IntOffset((fraction * widthPx - radiusPx).roundToInt(), 0)
                }
                .size(if (focused) 20.dp else 12.dp)
                .background(knobColor, CircleShape)
        )
    }
}

/** Botão de comando da TV: ícone + rótulo, com realce de foco claro. */
@Composable
private fun TvCommandButton(
    icon: ImageVector,
    label: String,
    controller: TvCursorController?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    val base = if (controller != null) {
        if (focusRequester != null) {
            Modifier.tvFocus().tvCursorTarget(controller, focusRequester, onClick = onClick)
        } else {
            Modifier.tvFocus().tvCursorTarget(controller, onClick = onClick)
        }
    } else {
        Modifier.tvFocus().let {
            if (focusRequester != null) it.focusRequester(focusRequester) else it
        }
    }

    Button(
        onClick = onClick,
        modifier = modifier.then(base)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onPrimary
        )
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

/** Cicla Auto → 4K → 1080p → 720p → 480p → Auto. */
private fun VideoQuality.next(): VideoQuality {
    val values = VideoQuality.entries
    return values[(ordinal + 1) % values.size]
}
