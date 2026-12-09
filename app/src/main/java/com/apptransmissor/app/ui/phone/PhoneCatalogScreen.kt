package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apptransmissor.app.data.repository.MediaRepository

/** Catálogo completo: todas as faixas de conteúdo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneCatalogScreen(onOpen: (String) -> Unit) {
    val categories = MediaRepository.categories()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Catálogo") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
        ) {
            categories.forEach { category ->
                item(key = "header-${category.id}") {
                    MediaRow(
                        title = category.title,
                        items = category.items,
                        onOpen = onOpen
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
