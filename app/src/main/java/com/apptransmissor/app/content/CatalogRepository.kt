package com.apptransmissor.app.content

import android.content.Context
import com.apptransmissor.app.content.extension.ExtensionInfo
import com.apptransmissor.app.content.extension.ExtensionLoader
import com.apptransmissor.app.content.extension.ExtensionStore
import com.apptransmissor.app.content.extension.RemoteCatalogProvider
import com.apptransmissor.app.content.provider.BuiltInCatalogProvider
import com.apptransmissor.app.content.provider.ProviderRegistry
import com.apptransmissor.app.data.model.Episode
import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Catálogo agregado da Home: provedor embutido + extensões ativadas.
 *
 * É a fonte única usada pela Home e pelas telas de detalhe/player. O estado é
 * exposto como [StateFlow] para a UI reagir a mudanças (extensão ativada,
 * atualização de catálogo).
 */
object CatalogRepository {

    data class State(
        val categories: List<MediaCategory> = emptyList(),
        val extensions: List<ExtensionInfo> = emptyList(),
        val loading: Boolean = false,
        val message: String? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private lateinit var store: ExtensionStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var initialized = false

    /** Chama uma vez na inicialização do app (Application). */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        store = ExtensionStore(context.applicationContext)
        ProviderRegistry.clear()
        ProviderRegistry.register(BuiltInCatalogProvider)
        store.all().filter { it.enabled }.forEach { info ->
            ProviderRegistry.register(RemoteCatalogProvider(info))
        }
        refreshAsync()
    }

    fun findById(id: String): MediaItem? {
        _state.value.categories.forEach { category ->
            category.items.firstOrNull { it.id == id }?.let { return it }
        }
        return BuiltInCatalogProvider.findById(id)
    }

    fun nextEpisode(item: MediaItem, currentEpisodeId: String?): Episode? {
        if (!item.isSeries) return null
        val index = item.episodes.indexOfFirst { it.id == currentEpisodeId }
        return if (index in 0 until item.episodes.size - 1) item.episodes[index + 1] else null
    }

    fun extensions(): List<ExtensionInfo> = store.all()

    fun refreshAsync() {
        scope.launch { refresh() }
    }

    suspend fun refresh() {
        _state.update { it.copy(loading = true, message = null) }
        runCatching {
            ProviderRegistry.all().flatMap { provider ->
                runCatching { provider.categories() }.getOrDefault(emptyList())
            }
        }.onSuccess { categories ->
            _state.update {
                it.copy(categories = categories, loading = false, extensions = store.all())
            }
        }.onFailure { error ->
            _state.update { it.copy(loading = false, message = error.message) }
        }
    }

    /**
     * Ativa uma extensão a partir da URL colada pelo usuário.
     * Valida o manifesto e o catálogo antes de salvar.
     */
    suspend fun addExtension(url: String): Result<ExtensionInfo> {
        // A URL é usada exatamente como colada (sem caminhos extras).
        val normalized = ExtensionLoader.normalizeUrl(url)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Cole a URL do provedor"))
        }
        return runCatching {
            val manifest = ExtensionLoader.fetchManifest(normalized)
            val info = ExtensionInfo(
                id = manifest.id,
                name = manifest.name,
                url = normalized,
                enabled = true,
                description = manifest.description,
                version = manifest.version,
                author = manifest.author
            )
            val provider = RemoteCatalogProvider(info)
            val itemCount = provider.categories().sumOf { it.items.size }
            val saved = info.copy(lastUpdated = System.currentTimeMillis(), itemCount = itemCount)
            store.save(saved)
            ProviderRegistry.register(provider)
            refresh()
            _state.update {
                it.copy(
                    message = if (itemCount == 0) {
                        "Extensão \"${saved.name}\" ativada, mas o catálogo voltou vazio — confira a URL"
                    } else {
                        "Extensão \"${saved.name}\" ativada ($itemCount itens)"
                    }
                )
            }
            saved
        }
    }

    fun toggleExtension(id: String, enabled: Boolean) {
        store.setEnabled(id, enabled)
        val info = store.all().firstOrNull { it.id == id } ?: return
        if (enabled) {
            ProviderRegistry.register(RemoteCatalogProvider(info))
        } else {
            ProviderRegistry.unregister("ext-${info.id}")
        }
        refreshAsync()
    }

    fun removeExtension(id: String) {
        store.remove(id)
        ProviderRegistry.unregister("ext-$id")
        refreshAsync()
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    /** Filtra as faixas por título ou gênero (usado na busca da Home). */
    fun filter(categories: List<MediaCategory>, query: String): List<MediaCategory> {
        val q = query.trim()
        if (q.isEmpty()) return categories
        return categories.mapNotNull { category ->
            val items = category.items.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.genre.contains(q, ignoreCase = true)
            }
            if (items.isEmpty()) null else category.copy(items = items)
        }
    }
}
