package com.apptransmissor.app.content.provider

/**
 * Registro de provedores de conteúdo ativos.
 *
 * O catálogo da Home é a concatenação dos provedores registrados aqui: o
 * provedor embutido (demonstração) mais as extensões ativadas pelo usuário.
 */
object ProviderRegistry {

    private val providers = linkedMapOf<String, ContentProvider>()
    private val lock = Any()

    fun register(provider: ContentProvider) {
        synchronized(lock) { providers[provider.id] = provider }
    }

    fun unregister(id: String) {
        synchronized(lock) { providers.remove(id) }
    }

    fun get(id: String): ContentProvider? = synchronized(lock) { providers[id] }

    fun all(): List<ContentProvider> = synchronized(lock) { providers.values.toList() }

    fun clear() = synchronized(lock) { providers.clear() }
}
