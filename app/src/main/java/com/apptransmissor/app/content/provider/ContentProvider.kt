package com.apptransmissor.app.content.provider

import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem

/**
 * Provedor de conteúdo (catálogo).
 *
 * É a peça central do sistema de extensões: qualquer fonte que consiga devolver
 * uma lista de [MediaCategory] pode ser plugada na Home. O app já vem com o
 * [BuiltInCatalogProvider] (conteúdo de demonstração) e aceita provedores
 * externos carregados por JSON (veja `content/extension`).
 */
interface ContentProvider {

    /** Identificador estável (ex.: "builtin", "ext-animes"). */
    val id: String

    /** Nome de exibição. */
    val name: String

    /** Faixas de conteúdo (categorias com carrossel de itens). */
    suspend fun categories(): List<MediaCategory>

    /** Todos os itens, achatados. */
    suspend fun allItems(): List<MediaItem> = categories().flatMap { it.items }
}
