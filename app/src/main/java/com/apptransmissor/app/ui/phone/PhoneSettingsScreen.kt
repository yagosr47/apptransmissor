package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.apptransmissor.app.BuildConfig
import com.apptransmissor.app.R
import com.apptransmissor.app.ServiceLocator
import com.apptransmissor.app.core.device.DevicePosture

/** Ajustes simples: informações do app e do modo de operação. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneSettingsScreen() {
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
                    headlineContent = { Text("Versão") },
                    supportingContent = { Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") }
                )
            }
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
                    supportingContent = { Text("INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE") }
                )
            }
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "A transmissão envia apenas a URL direta do vídeo, o timestamp, o " +
                        "idioma do áudio e a legenda selecionada. A TV reproduz na maior " +
                        "resolução disponível (1080p/4K) e o celular vira um controle remoto.",
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}
