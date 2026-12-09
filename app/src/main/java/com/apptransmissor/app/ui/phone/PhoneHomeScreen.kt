package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.apptransmissor.app.data.repository.MediaRepository
import com.apptransmissor.app.ui.common.PosterImage

/** Tela inicial: destaque + faixas de conteúdo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneHomeScreen(onOpen: (String) -> Unit) {
    val categories = MediaRepository.categories()
    val featured = categories.firstOrNull()?.items?.firstOrNull()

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
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clickable { onOpen(featured.id) }
                    ) {
                        Column {
                            PosterImage(
                                url = featured.backdropUrl,
                                contentDescription = featured.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                            )
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = featured.title,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = featured.description,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            categories.forEach { category ->
                item(key = category.id) {
                    MediaRow(
                        title = category.title,
                        items = category.items,
                        onOpen = onOpen
                    )
                }
            }
        }
    }
}
