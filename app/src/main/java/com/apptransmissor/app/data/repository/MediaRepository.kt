package com.apptransmissor.app.data.repository

import com.apptransmissor.app.content.provider.BuiltInCatalogProvider
import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem

/**
 * Fachada do catálogo embutido (conteúdo de demonstração).
 *
 * O catálogo da Home agora é montado por `content/CatalogRepository`, que junta o
 * provedor embutido e as extensões ativadas. Esta classe permanece como atalho
 * síncrono para o conteúdo embutido (testes e telas antigas).
 */
object MediaRepository {

    fun categories(): List<MediaCategory> = BuiltInCatalogProvider.categoriesSync()

    fun allItems(): List<MediaItem> = BuiltInCatalogProvider.allItemsSync()

    fun findById(id: String): MediaItem? = BuiltInCatalogProvider.findById(id)

    fun nextEpisode(item: MediaItem, currentEpisodeId: String?): com.apptransmissor.app.data.model.Episode? =
        BuiltInCatalogProvider.nextEpisode(item, currentEpisodeId)
}
