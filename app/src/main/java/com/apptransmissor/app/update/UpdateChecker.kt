package com.apptransmissor.app.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Informação da release mais recente do app. */
data class UpdateInfo(
    /** Título da release (ex.: "Build 123 (debug)"). */
    val name: String,
    val tagName: String,
    val publishedAt: String,
    /** URL direta do APK (o link estável da release "latest"). */
    val downloadUrl: String,
    val apkFileName: String
)

/**
 * Verificador de atualização do app.
 *
 * Consulta a API de releases do GitHub (a mesma fonte do link de download) e, se o
 * usuário quiser, baixa o APK e abre o instalador do sistema — assim a TV não
 * precisa caçar o link no navegador.
 *
 * O app **não** instala sozinho: o sistema sempre pede confirmação.
 */
object UpdateChecker {

    private const val REPO = "yagosr47/apptransmissor"
    private const val API_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val FALLBACK_URL =
        "https://github.com/$REPO/releases/latest/download/app-debug.apk"
    private const val APK_FILE_NAME = "update.apk"

    /** Consulta a release mais recente. Lança exceção se a rede falhar. */
    suspend fun fetchLatest(): UpdateInfo = withContext(Dispatchers.IO) {
        val json = JSONObject(httpGet(API_URL))
        val assets = json.optJSONArray("assets")
        val asset = (0 until (assets?.length() ?: 0))
            .mapNotNull { index -> assets?.optJSONObject(index) }
            .firstOrNull { it.optString("name").endsWith(".apk") }

        UpdateInfo(
            name = json.optString("name").ifBlank { json.optString("tag_name") },
            tagName = json.optString("tag_name"),
            publishedAt = json.optString("published_at"),
            downloadUrl = asset?.optString("browser_download_url").orEmpty().ifBlank { FALLBACK_URL },
            apkFileName = asset?.optString("name")?.ifBlank { APK_FILE_NAME } ?: APK_FILE_NAME
        )
    }

    /** Baixa o APK para o `filesDir`. Devolve o arquivo. */
    suspend fun download(context: Context, info: UpdateInfo): File = withContext(Dispatchers.IO) {
        val out = File(context.filesDir, APK_FILE_NAME)
        val conn = open(info.downloadUrl)
        try {
            conn.inputStream.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            conn.disconnect()
        }
        out
    }

    /** Abre o instalador do sistema para o APK baixado. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun httpGet(url: String): String {
        val conn = open(url)
        return try {
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
}
