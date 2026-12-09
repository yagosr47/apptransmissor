package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.apptransmissor.app.BuildConfig
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.device.DevicePosture
import com.apptransmissor.app.update.UpdateChecker
import com.apptransmissor.app.update.UpdateInfo
import kotlinx.coroutines.launch

/** Ajustes: informações do app, modo de operação e verificação de atualização. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneSettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    fun verify() {
        checking = true
        status = null
        scope.launch {
            runCatching { UpdateChecker.fetchLatest() }
                .onSuccess { info = it }
                .onFailure { status = it.message ?: "erro de rede" }
            checking = false
        }
    }

    fun downloadAndInstall() {
        val current = info ?: return
        downloading = true
        status = null
        scope.launch {
            val apk = runCatching { UpdateChecker.download(context, current) }.getOrNull()
            downloading = false
            if (apk != null) {
                UpdateChecker.install(context, apk)
            } else {
                status = context.getString(R.string.atualizar_download_falha)
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_ajustes)) }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.atualizar_titulo)) },
                    supportingContent = {
                        Text(
                            stringResource(
                                R.string.atualizar_versao_app,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE
                            )
                        )
                    }
                )
            }
            item {
                Button(
                    onClick = { verify() },
                    enabled = !checking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        stringResource(
                            if (checking) R.string.atualizar_verificando
                            else R.string.atualizar_verificar
                        )
                    )
                }
            }

            info?.let { update ->
                item {
                    ListItem(
                        headlineContent = {
                            Text(stringResource(R.string.atualizar_ultima_release, update.name))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.atualizar_publicada_em, update.publishedAt))
                        }
                    )
                }
                item {
                    Button(
                        onClick = { downloadAndInstall() },
                        enabled = !downloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            stringResource(
                                if (downloading) R.string.atualizar_baixando
                                else R.string.atualizar_baixar_instalar
                            )
                        )
                    }
                }
            }

            status?.let { message ->
                item {
                    Text(
                        text = stringResource(R.string.atualizar_erro, message),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }

            item {
                ListItem(
                    headlineContent = { Text("Modo") },
                    supportingContent = {
                        Text(
                            if (ServiceLocator.posture == DevicePosture.TV) "TV (landscape, D-Pad)"
                            else "Celular (toque)"
                        )
                    }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Permissões") },
                    supportingContent = {
                        Text(
                            "INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, " +
                                "REQUEST_INSTALL_PACKAGES"
                        )
                    }
                )
            }
            item {
                Text(
                    text = stringResource(R.string.atualizar_obs) + "\n\n" +
                        "A transmissão envia apenas a URL direta do vídeo, o timestamp, o " +
                        "idioma do áudio e a legenda selecionada. A TV reproduz na maior " +
                        "resolução disponível (1080p/4K) e o celular vira um controle remoto.",
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}
