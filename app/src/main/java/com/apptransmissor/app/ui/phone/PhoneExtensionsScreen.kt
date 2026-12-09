package com.apptransmissor.app.ui.phone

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apptransmissor.app.R
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.content.extension.ExtensionInfo
import kotlinx.coroutines.launch

/**
 * Aba **Extensões** do celular: cole a URL de um manifesto/catálogo externo e
 * ative com um clique. O conteúdo aparece na tela inicial.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneExtensionsScreen() {
    val state by CatalogRepository.state.collectAsStateWithLifecycle()
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun activate() {
        if (busy || url.isBlank()) return
        busy = true
        scope.launch {
            val result = CatalogRepository.addExtension(url)
            busy = false
            url = ""
            snackbar.showSnackbar(
                result.fold(
                    onSuccess = { "Extensão \"${it.name}\" ativada" },
                    onFailure = { it.message ?: "Falha ao ativar a extensão" }
                )
            )
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.extensoes_titulo)) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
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
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { activate() },
                    enabled = !busy && url.isNotBlank()
                ) {
                    Text(stringResource(R.string.extensoes_adicionar))
                }
                OutlinedButton(
                    onClick = { CatalogRepository.refreshAsync() },
                    enabled = !busy
                ) {
                    Text(stringResource(R.string.extensoes_atualizar))
                }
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
                        PhoneExtensionRow(
                            info = info,
                            onToggle = { CatalogRepository.toggleExtension(info.id, !info.enabled) },
                            onRemove = { CatalogRepository.removeExtension(info.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneExtensionRow(
    info: ExtensionInfo,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(info.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    info.url,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
                if (info.itemCount > 0) {
                    Text(
                        stringResource(R.string.extensoes_itens, info.itemCount),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Switch(checked = info.enabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.extensoes_remover))
            }
        }
    }
}
