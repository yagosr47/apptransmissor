package com.apptransmissor.app.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.TvCursorController
import com.apptransmissor.app.core.ui.focus.TvCursorHost

/** Navegação da TV (controlada manualmente para garantir o foco do D-Pad). */
sealed interface TvScreen {
    data object Home : TvScreen
    data class Detail(val mediaId: String) : TvScreen
    data class Player(val mediaId: String?, val episodeId: String?, val sourceIndex: Int) : TvScreen
}

/**
 * Raiz da interface da TV.
 *
 * Envolve todo o conteúdo com o [TvCursorHost], que desenha a bolinha do cursor
 * virtual e faz as setas do D-pad movimentá-la (OK clica no elemento sob ela).
 */
@Composable
fun TvApp() {
    var screen by remember { mutableStateOf<TvScreen>(TvScreen.Home) }
    val cursor = remember { TvCursorController() }

    CompositionLocalProvider(LocalTvCursorController provides cursor) {
        TvCursorHost(controller = cursor) {
            TvAppContent(
                screen = screen,
                onScreenChange = { screen = it }
            )
        }
    }
}

@Composable
private fun TvAppContent(
    screen: TvScreen,
    onScreenChange: (TvScreen) -> Unit
) {
    // Quando o celular pede reprodução, a TV abre o player automaticamente.
    val receiver = ServiceLocator.tvReceiver
    LaunchedEffect(receiver) {
        receiver?.playRequested?.collect {
            onScreenChange(TvScreen.Player(mediaId = null, episodeId = null, sourceIndex = 0))
        }
    }

    val back: () -> Unit = {
        onScreenChange(
            when (val s = screen) {
                is TvScreen.Player ->
                    if (s.mediaId != null) TvScreen.Detail(s.mediaId) else TvScreen.Home
                is TvScreen.Detail -> TvScreen.Home
                TvScreen.Home -> TvScreen.Home
            }
        )
    }

    BackHandler(enabled = screen !is TvScreen.Home) { back() }

    when (val s = screen) {
        TvScreen.Home -> TvHomeScreen(
            onOpenDetail = { onScreenChange(TvScreen.Detail(it)) },
            onPlay = { id, episodeId, source -> onScreenChange(TvScreen.Player(id, episodeId, source)) }
        )

        is TvScreen.Detail -> TvDetailScreen(
            mediaId = s.mediaId,
            onBack = { onScreenChange(TvScreen.Home) },
            onPlay = { episodeId, source -> onScreenChange(TvScreen.Player(s.mediaId, episodeId, source)) }
        )

        is TvScreen.Player -> TvPlayerScreen(
            mediaId = s.mediaId,
            episodeId = s.episodeId,
            sourceIndex = s.sourceIndex,
            onBack = back
        )
    }
}
