package com.apptransmissor.app.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.apptransmissor.app.R
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.content.extension.ExtensionInfo
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import kotlinx.coroutines.launch

/**
 * Aba **Extensões** da TV: cole a URL de um manifesto/catálogo e ative com um
 * clique. As extensões ativadas passam a alimentar a tela inicial.
 */
@Composable
fun TvExtensionsScreen() {
    val state by CatalogRepository.state.collectAsStateWithLifecycle()
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cursor = LocalTvCursorController.current
    val urlFocus = remember { FocusRequester() }

    fun activate() {
        if (busy || url.isBlank()) return
        busy = true
        scope.launch {
            CatalogRepository.addExtension(url)
            busy = false
            url = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp)
    ) {
        Text(
            text = stringResource(R.string.extensoes_titulo),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(R.string.extensoes_descricao),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text(stringResource(R.string.extensoes_url_hint)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(urlFocus)
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val addModifier = if (cursor != null) {
                Modifier.tvFocus().tvCursorTarget(cursor) { activate() }
            } else {
                Modifier.tvFocus()
            }
            Button(
                onClick = { activate() },
                enabled = !busy && url.isNotBlank(),
                modifier = addModifier
            ) {
                Text(stringResource(R.string.extensoes_adicionar))
            }

            val refreshModifier = if (cursor != null) {
                Modifier.tvFocus().tvCursorTarget(cursor) { CatalogRepository.refreshAsync() }
            } else {
                Modifier.tvFocus()
            }
            Button(
                onClick = { CatalogRepository.refreshAsync() },
                enabled = !busy,
                modifier = refreshModifier
            ) {
                Text(stringResource(R.string.extensoes_atualizar))
            }
        }

        state.message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        if (busy) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.extensoes_carregando),
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.extensoes_ativas),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))

        if (state.extensions.isEmpty()) {
            Text(
                stringResource(R.string.extensoes_nenhuma),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.extensions, key = { it.id }) { info ->
                    TvExtensionRow(
                        info = info,
                        cursor = cursor,
                        onToggle = { CatalogRepository.toggleExtension(info.id, !info.enabled) },
                        onRemove = { CatalogRepository.removeExtension(info.id) }
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) { runCatching { urlFocus.requestFocus() } }
}

@Composable
private fun TvExtensionRow(
    info: ExtensionInfo,
    cursor: com.apptransmissor.app.core.ui.focus.TvCursorController?,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(info.name, style = MaterialTheme.typography.titleSmall)
            Text(info.url, style = MaterialTheme.typography.bodySmall)
            if (info.itemCount > 0) {
                Text(
                    stringResource(R.string.extensoes_itens, info.itemCount),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        val toggleModifier = if (cursor != null) {
            Modifier.tvFocus().tvCursorTarget(cursor) { onToggle() }
        } else {
            Modifier.tvFocus()
        }
        Button(onClick = onToggle, modifier = toggleModifier) {
            Text(if (info.enabled) "Desativar" else "Ativar")
        }
        val removeModifier = if (cursor != null) {
            Modifier.tvFocus().tvCursorTarget(cursor) { onRemove() }
        } else {
            Modifier.tvFocus()
        }
        Button(onClick = onRemove, modifier = removeModifier) {
            Text(stringResource(R.string.extensoes_remover))
        }
    }
}
