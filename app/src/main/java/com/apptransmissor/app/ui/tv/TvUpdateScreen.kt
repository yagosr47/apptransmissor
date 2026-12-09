package com.apptransmissor.app.ui.tv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.apptransmissor.app.BuildConfig
import com.apptransmissor.app.R
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import com.apptransmissor.app.update.UpdateChecker
import com.apptransmissor.app.update.UpdateInfo
import kotlinx.coroutines.launch

/**
 * Painel "Atualizar" da TV.
 *
 * Mostra a versão instalada, consulta a release mais recente do GitHub e, se o
 * usuário quiser, baixa o APK e abre o instalador do sistema (que sempre pede
 * confirmação). Instalar por cima mantém favoritos e extensões.
 */
@Composable
fun TvUpdatePanel() {
    val context = LocalContext.current
    val cursor = LocalTvCursorController.current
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

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.atualizar_titulo),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                R.string.atualizar_versao_app,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE
            ),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(16.dp))

        val verifyModifier = if (cursor != null) {
            Modifier.tvFocus().tvCursorTarget(cursor) { verify() }
        } else {
            Modifier.tvFocus()
        }
        Button(
            onClick = { verify() },
            enabled = !checking,
            modifier = verifyModifier
        ) {
            Text(
                stringResource(
                    if (checking) R.string.atualizar_verificando
                    else R.string.atualizar_verificar
                )
            )
        }

        info?.let { update ->
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.atualizar_ultima_release, update.name),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = stringResource(R.string.atualizar_publicada_em, update.publishedAt),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(12.dp))

            val installModifier = if (cursor != null) {
                Modifier.tvFocus().tvCursorTarget(cursor) { downloadAndInstall() }
            } else {
                Modifier.tvFocus()
            }
            Button(
                onClick = { downloadAndInstall() },
                enabled = !downloading,
                modifier = installModifier
            ) {
                Text(
                    stringResource(
                        if (downloading) R.string.atualizar_baixando
                        else R.string.atualizar_baixar_instalar
                    )
                )
            }
        }

        status?.let { message ->
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.atualizar_erro, message),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.atualizar_obs),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
