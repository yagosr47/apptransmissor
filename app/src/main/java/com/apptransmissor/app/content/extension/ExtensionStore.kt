package com.apptransmissor.app.content.extension

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistência das extensões ativadas (SharedPreferences + JSON).
 *
 * Cada extensão guarda a URL do manifesto; o catálogo é buscado de novo a cada
 * atualização, então o conteúdo externo não fica preso a uma versão antiga.
 */
class ExtensionStore(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(): List<ExtensionInfo> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.toInfo()
            }
        }.getOrDefault(emptyList())
    }

    fun save(info: ExtensionInfo) {
        val list = all().filter { it.id != info.id }.toMutableList()
        list.add(info)
        persist(list)
    }

    fun setEnabled(id: String, enabled: Boolean) {
        persist(all().map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun remove(id: String) {
        persist(all().filter { it.id != id })
    }

    private fun persist(list: List<ExtensionInfo>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private fun JSONObject.toInfo(): ExtensionInfo = ExtensionInfo(
        id = optString("id"),
        name = optString("name"),
        url = optString("url"),
        enabled = optBoolean("enabled", true),
        description = optString("description"),
        version = optString("version"),
        author = optString("author"),
        lastUpdated = optLong("lastUpdated", 0L),
        itemCount = optInt("itemCount", 0)
    )

    private fun ExtensionInfo.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("url", url)
        put("enabled", enabled)
        put("description", description)
        put("version", version)
        put("author", author)
        put("lastUpdated", lastUpdated)
        put("itemCount", itemCount)
    }

    private companion object {
        const val PREFS = "apptransmissor_extensions"
        const val KEY = "extensions"
    }
}
