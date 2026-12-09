package com.apptransmissor.app.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.apptransmissor.app.ServiceLocator

/** Navegação da TV (controlada manualmente para garantir o foco do D-Pad). */
sealed interface TvScreen {
    data object Home : TvScreen
    data class Detail(val mediaId: String) : TvScreen
    data class Player(val mediaId: String?, val episodeId: String?, val sourceIndex: Int) : TvScreen
}

@Composable
fun TvApp() {
    var screen by remember { mutableStateOf<TvScreen>(TvScreen.Home) }

    // Quando o celular pede reprodução, a TV abre o player automaticamente.
    val receiver = ServiceLocator.tvReceiver
    LaunchedEffect(receiver) {
        receiver?.playRequested?.collect {
            screen = TvScreen.Player(mediaId = null, episodeId = null, sourceIndex = 0)
        }
    }

    val back: () -> Unit = {
        screen = when (val s = screen) {
            is TvScreen.Player ->
                if (s.mediaId != null) TvScreen.Detail(s.mediaId) else TvScreen.Home
            is TvScreen.Detail -> TvScreen.Home
            TvScreen.Home -> TvScreen.Home
        }
    }

    BackHandler(enabled = screen !is TvScreen.Home) { back() }

    when (val s = screen) {
        TvScreen.Home -> TvHomeScreen(
            onOpenDetail = { screen = TvScreen.Detail(it) },
            onPlay = { id, episodeId, source -> screen = TvScreen.Player(id, episodeId, source) }
        )

        is TvScreen.Detail -> TvDetailScreen(
            mediaId = s.mediaId,
            onBack = { screen = TvScreen.Home },
            onPlay = { episodeId, source -> screen = TvScreen.Player(s.mediaId, episodeId, source) }
        )

        is TvScreen.Player -> TvPlayerScreen(
            mediaId = s.mediaId,
            episodeId = s.episodeId,
            sourceIndex = s.sourceIndex,
            onBack = back
        )
    }
}
