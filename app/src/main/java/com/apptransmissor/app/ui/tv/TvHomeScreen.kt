package com.apptransmissor.app.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Border
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apptransmissor.app.R
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.data.repository.MediaRepository
import com.apptransmissor.app.transmit.CastConstants
import com.apptransmissor.app.ui.common.PosterImage

/**
 * Tela inicial da TV: 100% navegável por D-Pad.
 *  - Abas (Filmes / Séries / Transmitir) com foco inicial;
 *  - Cards focáveis com escala + borda;
 *  - Nada de elementos que exijam toque na tela.
 */
@Composable
fun TvHomeScreen(
    onOpenDetail: (String) -> Unit,
    onPlay: (String, String?, Int) -> Unit
) {
    val categories = MediaRepository.categories()
    var tab by remember { mutableIntStateOf(0) }
    val firstTabFocus = remember { FocusRequester() }
    val firstCardFocus = remember { FocusRequester() }
    val cursor = LocalTvCursorController.current

    val tabs = listOf(
        stringResource(R.string.tv_tab_filmes),
        stringResource(R.string.tv_tab_series),
        stringResource(R.string.tv_tab_dispositivos)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 32.dp)
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = stringResource(R.string.tv_instrucao),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = "Cursor virtual: as setas movem a bolinha • OK clica • Menu liga/desliga",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            tabs.forEachIndexed { index, label ->
                val modifier = if (cursor != null) {
                    Modifier
                        .tvFocus(focusedScale = 1.05f)
                        .tvCursorTarget(
                            controller = cursor,
                            focusRequester = if (index == 0) firstTabFocus else null,
                            onClick = { tab = index }
                        )
                } else {
                    Modifier
                        .tvFocus(focusedScale = 1.05f)
                        .let { if (index == 0) it.focusRequester(firstTabFocus) else it }
                }
                Button(onClick = { tab = index }, modifier = modifier) {
                    Text(label)
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        if (tab == 2) {
            TvCastPanel()
        } else {
            val visible = categories.filter {
                if (tab == 0) it.id != "cat-series" else it.id == "cat-series"
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                visible.forEach { category ->
                    item(key = category.id) {
                        Column {
                            Text(category.title, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                items(category.items, key = { it.id }) { item ->
                                    val isFirst = category.items.firstOrNull()?.id == item.id
                                    val cardModifier = if (cursor != null) {
                                        Modifier.tvCursorTarget(
                                            controller = cursor,
                                            focusRequester = if (isFirst) firstCardFocus else null,
                                            onClick = { onOpenDetail(item.id) }
                                        )
                                    } else {
                                        Modifier.let {
                                            if (isFirst) it.focusRequester(firstCardFocus) else it
                                        }
                                    }
                                    TvMediaCard(
                                        item = item,
                                        onClick = { onOpenDetail(item.id) },
                                        modifier = cardModifier
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(tab) {
        runCatching {
            if (tab == 2) firstTabFocus.requestFocus() else firstCardFocus.requestFocus()
        }
    }
}

@Composable
fun TvMediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.width(180.dp),
        scale = CardDefaults.scale(focusedScale = 1.08f),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(3.dp, Color(0xFFFF668F)),
                shape = RoundedCornerShape(12.dp)
            )
        )
    ) {
        Column {
            PosterImage(
                url = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp
                )
            )
            Text(
                text = "${item.genre} • ${item.year}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = 12.dp, end = 12.dp, bottom = 12.dp
                )
            )
        }
    }
}

@Composable
private fun TvCastPanel() {
    Column {
        Text(stringResource(R.string.tv_receptor_ativo), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Receptor local ws://0.0.0.0:${CastConstants.LOCAL_PORT}\n" +
                "Anunciado na rede como _apptransmissor._tcp.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "No celular, abra o AppTransmissor, toque em Transmitir e escolha esta TV. " +
                "A TV baixa e reproduz o vídeo direto da fonte, em 1080p/4K.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
