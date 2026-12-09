package com.apptransmissor.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.R
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.data.repository.FavoritesRepository
import com.apptransmissor.app.ui.common.PosterImage

/** Detalhe do conteúdo na TV, com foco inicial no botão principal. */
@Composable
fun TvDetailScreen(
    mediaId: String,
    onBack: () -> Unit,
    onPlay: (episodeId: String?, sourceIndex: Int) -> Unit
) {
    val item = remember(mediaId) { CatalogRepository.findById(mediaId) }
    val primaryFocus = remember { FocusRequester() }
    val firstEpisodeFocus = remember { FocusRequester() }
    val cursor = LocalTvCursorController.current
    val favorites by FavoritesRepository.ids.collectAsStateWithLifecycle()
    val isFavorite = item != null && item.id in favorites

    if (item == null) {
        Column(Modifier.fillMaxSize().padding(48.dp)) {
            Text("Conteúdo não encontrado", style = MaterialTheme.typography.titleLarge)
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(48.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        PosterImage(
            url = item.posterUrl,
            contentDescription = item.title,
            modifier = Modifier
                .width(280.dp)
                .height(400.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "${item.genre} • ${item.year} • ${item.rating}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))
            Text(item.description, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val playModifier = if (cursor != null) {
                    Modifier
                        .tvCursorTarget(cursor, primaryFocus) { onPlay(null, 0) }
                        .tvFocus()
                } else {
                    Modifier
                        .focusRequester(primaryFocus)
                        .tvFocus()
                }
                val canPlay = item.sources.isNotEmpty()
                Button(
                    onClick = { onPlay(null, 0) },
                    enabled = !item.isSeries && canPlay,
                    modifier = playModifier
                ) {
                    Text(
                        if (canPlay) "Reproduzir" else stringResource(R.string.sem_fonte)
                    )
                }
                val backModifier = if (cursor != null) {
                    Modifier.tvCursorTarget(cursor) { onBack() }.tvFocus()
                } else {
                    Modifier.tvFocus()
                }
                Button(onClick = onBack, modifier = backModifier) {
                    Text("Voltar")
                }
                val favoriteModifier = if (cursor != null) {
                    Modifier.tvFocus().tvCursorTarget(cursor) { FavoritesRepository.toggle(item.id) }
                } else {
                    Modifier.tvFocus()
                }
                Button(
                    onClick = { FavoritesRepository.toggle(item.id) },
                    modifier = favoriteModifier
                ) {
                    Text(
                        stringResource(
                            if (isFavorite) R.string.favorito else R.string.favoritar
                        )
                    )
                }
            }

            if (item.isSeries) {
                Spacer(Modifier.height(24.dp))
                Text("Episódios", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(item.episodes, key = { it.id }) { episode ->
                        val isFirst = episode == item.episodes.firstOrNull()
                        val episodeModifier = if (cursor != null) {
                            Modifier
                                .fillMaxWidth()
                                .tvCursorTarget(
                                    controller = cursor,
                                    focusRequester = if (isFirst) firstEpisodeFocus else null,
                                    onClick = { onPlay(episode.id, 0) }
                                )
                                .tvFocus()
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .let { if (isFirst) it.focusRequester(firstEpisodeFocus) else it }
                                .tvFocus()
                        }
                        Button(
                            onClick = { onPlay(episode.id, 0) },
                            modifier = episodeModifier
                        ) {
                            Text("${episode.number}. ${episode.title}")
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(item.isSeries) {
        runCatching {
            if (item.isSeries) firstEpisodeFocus.requestFocus() else primaryFocus.requestFocus()
        }
    }
}
