package com.apptransmissor.app.ui.phone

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.content.CatalogRepository

/** Catálogo completo: todas as faixas de conteúdo (embutidas + extensões). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneCatalogScreen(onOpen: (String) -> Unit) {
    val state by CatalogRepository.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { CatalogRepository.refresh() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Catálogo") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
        ) {
            state.categories.forEach { category ->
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
