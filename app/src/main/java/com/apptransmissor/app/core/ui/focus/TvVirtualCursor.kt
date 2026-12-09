package com.apptransmissor.app.core.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Cursor virtual da TV (estilo "mouse").
 *
 * O controle remoto não tem touchscreen, então a seta do D-pad move uma bolinha
 * desenhada na tela. O elemento clicável sob a bolinha recebe foco (escala +
 * borda) e o botão OK dispara o clique — como no cursor do app Downloader.
 *
 * Uso:
 *  - envolva a árvore da TV com [TvCursorHost];
 *  - marque cada elemento clicável com `Modifier.tvCursorTarget { ... }`.
 */
val LocalTvCursorController = staticCompositionLocalOf<TvCursorController?> { null }

private val CURSOR_COLOR = Color(0xFFFF668F)
private const val SNAP_RADIUS_PX = 220f
private const val EDGE_MARGIN_PX = 90f

/** Um elemento clicável conhecido pelo cursor virtual. */
class TvCursorTarget(
    val id: Any,
    val bounds: Rect,
    val onClick: () -> Unit,
    val focusRequester: FocusRequester,
    /**
     * Quando definido, ←/→ ajustam **este** alvo (ex.: barra de seek) em vez de
     * moverem a bolinha. O OK continua sendo `onClick`.
     */
    val onHorizontalKey: ((direction: Int) -> Unit)? = null
)

/**
 * Controlador do cursor virtual: posição em pixels, alvos registrados e o
 * tratamento das teclas do D-pad.
 */
class TvCursorController {

    var position by mutableStateOf(Offset.Zero)
        private set

    var hostOrigin by mutableStateOf(Offset.Zero)
        private set

    var hostSize by mutableStateOf(Size.Zero)
        private set

    var enabled by mutableStateOf(true)
        private set

    /** Id do alvo sob a bolinha (para o realce de foco acompanhar o cursor). */
    var targetId by mutableStateOf<Any?>(null)
        private set

    /**
     * Chamado a cada tecla do D-pad/OK consumida (usuário "mexeu" no controle).
     * A UI usa isso para reaparecer (auto-hide) e reiniciar o temporizador.
     */
    var onUserActivity: ((key: Key?) -> Unit)? = null

    private val targets = mutableStateListOf<TvCursorTarget>()
    private var centered = false

    fun setHostBounds(origin: Offset, size: Size) {
        hostOrigin = origin
        hostSize = size
        if (!centered && size.width > 0f && size.height > 0f) {
            centered = true
            position = Offset(size.width / 2f, size.height / 2f)
            updateTarget()
        }
    }

    fun toggle() { enabled = !enabled }

    fun register(target: TvCursorTarget) {
        targets.removeAll { it.id == target.id }
        targets.add(target)
        updateTarget()
    }

    fun unregister(id: Any) {
        targets.removeAll { it.id == id }
        updateTarget()
    }

    fun move(direction: FocusDirection) {
        val step = movementStep()
        val dx = when (direction) {
            FocusDirection.Left -> -step
            FocusDirection.Right -> step
            else -> 0f
        }
        val dy = when (direction) {
            FocusDirection.Up -> -step
            FocusDirection.Down -> step
            else -> 0f
        }
        moveBy(dx, dy)
    }

    fun moveBy(dx: Float, dy: Float) {
        if (hostSize == Size.Zero) return
        val maxX = (hostSize.width - 1f).coerceAtLeast(0f)
        val maxY = (hostSize.height - 1f).coerceAtLeast(0f)
        position = Offset(
            x = (position.x + dx).coerceIn(0f, maxX),
            y = (position.y + dy).coerceIn(0f, maxY)
        )
        updateTarget()
    }

    /** Alvo atual: o que está sob a bolinha ou o mais próximo (para o realce). */
    fun currentTarget(): TvCursorTarget? {
        val pos = rootPosition()
        return targets.firstOrNull { it.id == targetId }
            ?: targets.firstOrNull { it.bounds.contains(pos) }
    }

    /** Dispara o clique do alvo sob a bolinha. Retorna false se não há alvo. */
    fun click(): Boolean {
        val target = currentTarget() ?: return false
        target.onClick()
        onUserActivity?.invoke(Key.DirectionCenter)
        return true
    }

    /**
     * Trata as teclas do D-pad. Retorna true quando o evento foi consumido
     * (para não mover o foco "por baixo" do cursor).
     */
    fun handleKeyEvent(event: KeyEvent, focusManager: FocusManager): Boolean {
        if (!enabled) return false
        if (event.type != KeyEventType.KeyDown) return false

        val handled = when (event.key) {
            Key.DirectionUp -> { moveAndPush(FocusDirection.Up, focusManager); true }
            Key.DirectionDown -> { moveAndPush(FocusDirection.Down, focusManager); true }
            Key.DirectionLeft, Key.DirectionRight -> {
                val direction = if (event.key == Key.DirectionLeft) -1 else 1
                val handler = currentTarget()?.onHorizontalKey
                if (handler != null) {
                    handler(direction)
                } else {
                    moveAndPush(
                        if (direction < 0) FocusDirection.Left else FocusDirection.Right,
                        focusManager
                    )
                }
                true
            }
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> click()
            Key.Menu -> { toggle(); true }
            else -> false
        }
        if (handled) onUserActivity?.invoke(event.key)
        return handled
    }

    /**
     * Move o cursor e, se a bolinha chegou perto da borda sem achar outro alvo,
     * pede foco naquela direção — o que faz a lista rolar.
     */
    private fun moveAndPush(direction: FocusDirection, focusManager: FocusManager) {
        val previous = targetId
        move(direction)
        if (targetId == previous && nearEdge(direction)) {
            runCatching { focusManager.moveFocus(direction) }
        }
    }

    private fun nearEdge(direction: FocusDirection): Boolean = when (direction) {
        FocusDirection.Up -> position.y <= EDGE_MARGIN_PX
        FocusDirection.Down -> position.y >= hostSize.height - EDGE_MARGIN_PX
        FocusDirection.Left -> position.x <= EDGE_MARGIN_PX
        FocusDirection.Right -> position.x >= hostSize.width - EDGE_MARGIN_PX
        else -> false
    }

    private fun movementStep(): Float {
        // Passo proporcional à tela: TVs grandes precisam de passos maiores.
        val base = maxOf(hostSize.width, hostSize.height)
        return (base / 26f).coerceIn(18f, 70f)
    }

    private fun rootPosition(): Offset = hostOrigin + position

    private fun updateTarget() {
        if (targets.isEmpty()) {
            targetId = null
            return
        }
        val pos = rootPosition()
        val exact = targets.firstOrNull { it.bounds.contains(pos) }
        val candidate = exact ?: targets.minByOrNull { target ->
            (target.bounds.center - pos).getDistance()
        }?.takeIf { (it.bounds.center - pos).getDistance() <= SNAP_RADIUS_PX }

        if (candidate?.id != targetId) {
            targetId = candidate?.id
        }
    }
}

/**
 * Envolve a interface da TV: registra a área do cursor, trata o D-pad e
 * desenha a bolinha por cima de todo o conteúdo.
 */
@Composable
fun TvCursorHost(
    controller: TvCursorController = remember { TvCursorController() },
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val focusManager = LocalFocusManager.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                controller.setHostBounds(
                    origin = coords.positionInRoot(),
                    size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                )
            }
            .onPreviewKeyEvent { event -> controller.handleKeyEvent(event, focusManager) }
    ) {
        content()
        TvCursorBall(controller)
    }

    // Mantém o realce de foco sincronizado com a bolinha.
    LaunchedEffect(controller.targetId) {
        val target = controller.currentTarget() ?: return@LaunchedEffect
        runCatching { target.focusRequester.requestFocus() }
    }
}

/** A bolinha do cursor. */
@Composable
private fun TvCursorBall(controller: TvCursorController) {
    if (!controller.enabled) return
    val density = LocalDensity.current
    val sizeDp = 30.dp
    val sizePx = with(density) { sizeDp.toPx() }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (controller.position.x - sizePx / 2f).roundToInt(),
                    y = (controller.position.y - sizePx / 2f).roundToInt()
                )
            }
            .size(sizeDp)
            .border(3.dp, CURSOR_COLOR, CircleShape)
            .background(Color(0x55FF668F), CircleShape)
    )
}

/**
 * Marca um componente como alvo do cursor virtual.
 *
 * Registra a área do componente (para o cursor saber onde clicar) e o
 * `onClick` (para o OK disparar a ação). O foco visual acompanha a bolinha.
 *
 * @param focusRequester requester opcional, para também servir de foco inicial
 *   da tela (quando omitido, o cursor cria um requester interno).
 */
fun Modifier.tvCursorTarget(
    controller: TvCursorController,
    onClick: () -> Unit
): Modifier = tvCursorTarget(controller, focusRequester = null, onHorizontalKey = null, onClick = onClick)

/** Versão curta: usa o controller fornecido por [TvCursorHost]. */
fun Modifier.tvCursorTarget(onClick: () -> Unit): Modifier = composed {
    val controller = LocalTvCursorController.current
    if (controller == null) {
        this
    } else {
        this.tvCursorTarget(controller, focusRequester = null, onHorizontalKey = null, onClick = onClick)
    }
}

/**
 * Versão completa: além do clique, ←/→ podem ser delegados ao alvo (ex.: barra
 * de progresso), deixando o OK para a confirmação.
 */
fun Modifier.tvCursorTarget(
    controller: TvCursorController,
    focusRequester: FocusRequester? = null,
    onHorizontalKey: ((direction: Int) -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val internalRequester = remember { FocusRequester() }
    val requester = focusRequester ?: internalRequester
    val id = remember { Any() }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnHorizontalKey by rememberUpdatedState(onHorizontalKey)

    DisposableEffect(id) {
        onDispose { controller.unregister(id) }
    }

    this
        .focusRequester(requester)
        .onGloballyPositioned { coords ->
            controller.register(
                TvCursorTarget(
                    id = id,
                    bounds = coords.boundsInRoot(),
                    onClick = { currentOnClick() },
                    focusRequester = requester,
                    onHorizontalKey = currentOnHorizontalKey
                )
            )
        }
}
