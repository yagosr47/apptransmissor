package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.ui.common.PosterImage

/**
 * Tela inicial do celular: banner em destaque + carrosséis horizontais.
 *
 * O catálogo vem do [CatalogRepository], ou seja, do provedor embutido e das
 * extensões ativadas na aba **Extensões**.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneHomeScreen(
    onOpen: (String) -> Unit,
    onPlay: (String, String?, Int) -> Unit
) {
    val state by CatalogRepository.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { CatalogRepository.refresh() }

    val featured = state.categories.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()

    Scaffold(
        topBar = { TopAppBar(title = { Text("AppTransmissor") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (featured != null) {
                item(key = "featured") {
                    PhoneFeaturedBanner(
                        item = featured,
                        onOpen = onOpen,
                        onPlay = onPlay
                    )
                }
            }

            state.categories.forEach { category ->
                item(key = category.id) {
                    Column(
                        modifier = Modifier.padding(
                            start = 16.dp, end = 16.dp, top = 18.dp
                        )
                    ) {
                        Text(category.title, style = MaterialTheme.typography.titleLarge)
                        category.subtitle?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(category.items, key = { it.id }) { item ->
                                PhoneMediaCard(
                                    item = item,
                                    onClick = { onOpen(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneFeaturedBanner(
    item: MediaItem,
    onOpen: (String) -> Unit,
    onPlay: (String, String?, Int) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column {
            PosterImage(
                url = item.backdropUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            )
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${item.genre} • ${item.year} • ${item.rating}",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(onClick = { onPlay(item.id, null, 0) }) {
                        Text("Reproduzir")
                    }
                    Button(onClick = { onOpen(item.id) }) {
                        Text("Detalhes")
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneMediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .width(140.dp)
            .clickable { onClick() }
    ) {
        Column {
            PosterImage(
                url = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}
