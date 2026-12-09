package com.apptransmissor.app.ui.phone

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
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.util.Formatters
import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.data.model.MediaMime
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.data.repository.FavoritesRepository
import com.apptransmissor.app.media.download.DownloadRequest
import com.apptransmissor.app.transmit.PlayRequest
import com.apptransmissor.app.ui.common.PosterImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneDetailScreen(
    mediaId: String,
    onBack: () -> Unit,
    onPlay: (episodeId: String?, sourceIndex: Int) -> Unit
) {
    val item = remember(mediaId) { CatalogRepository.findById(mediaId) }
    val favorites by FavoritesRepository.ids.collectAsStateWithLifecycle()
    val isFavorite = item != null && item.id in favorites
    var showTransmit by remember { mutableStateOf(false) }
    var transmitMode by remember { mutableStateOf(TransmitMode.DIRECT) }

    // Fonte usada na transmissão: a primeira disponível (do item ou do 1º episódio).
    val firstSource = item?.sources?.firstOrNull()
        ?: item?.episodes?.firstOrNull()?.sources?.firstOrNull()
    // Download direto só para arquivos (HLS/DASH precisam de outro fluxo).
    val downloadSource = firstSource?.takeIf {
        it.mimeType != MediaMime.HLS && it.mimeType != MediaMime.DASH
    }
    val transmitDurationMs = item?.durationMs?.takeIf { it > 0 }
        ?: item?.episodes?.firstOrNull()?.durationMs ?: 0L

    if (item == null) {
        Scaffold(topBar = {
            TopAppBar(title = { Text("Conteúdo não encontrado") })
        }) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp)
            ) {
                Text("Este conteúdo não está mais disponível.")
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack) { Text("Voltar") }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { item.id.let(FavoritesRepository::toggle) }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = stringResource(R.string.favoritar),
                            tint = if (isFavorite) Color(0xFFFFC107) else Color.Unspecified
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                PosterImage(
                    url = item.backdropUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(item.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${item.genre} • ${item.year} • ${item.rating}",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(12.dp))
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                val canPlay = item.sources.isNotEmpty()
                Button(
                    onClick = { onPlay(null, 0) },
                    enabled = !item.isSeries && canPlay,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (canPlay) "Reproduzir" else stringResource(R.string.sem_fonte)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            transmitMode = TransmitMode.DIRECT
                            showTransmit = true
                        },
                        enabled = firstSource != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Cast, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.transmitir))
                    }
                    OutlinedButton(
                        onClick = {
                            transmitMode = TransmitMode.DOWNLOAD
                            showTransmit = true
                        },
                        enabled = downloadSource != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.baixar_e_transmitir))
                    }
                }
            }

            if (item.isSeries) {
                item {
                    SectionHeader("Episódios")
                }
                items(item.episodes, key = { it.id }) { episode ->
                    EpisodeRow(episode = episode) { onPlay(episode.id, 0) }
                }
            }
        }

        if (showTransmit && firstSource != null) {
            TransmitPickerDialog(
                devicesFlow = ServiceLocator.transmitter?.devices,
                mode = transmitMode,
                directRequest = PlayRequest(
                    url = firstSource.url,
                    mimeType = firstSource.mimeType,
                    title = item.title,
                    positionMs = 0L,
                    audioLanguage = null,
                    subtitleLanguage = null,
                    qualityHeight = null
                ),
                downloadRequest = downloadSource?.let { source ->
                    DownloadRequest(
                        source = source,
                        title = item.title,
                        expectedDurationMs = transmitDurationMs
                    )
                },
                // No modo "baixar e transmitir" o arquivo sai do celular: só pela
                // rede local (o app aberto na TV).
                allowCast = transmitMode == TransmitMode.DIRECT,
                onDismiss = { showTransmit = false }
            )
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PosterImage(
            url = episode.posterUrl,
            contentDescription = episode.title,
            modifier = Modifier
                .width(120.dp)
                .height(68.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "${episode.number}. ${episode.title}",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "${Formatters.msToTime(episode.durationMs)} • ${episode.description}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
