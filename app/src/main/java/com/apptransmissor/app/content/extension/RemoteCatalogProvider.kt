package com.apptransmissor.app.content.extension

import com.apptransmissor.app.content.provider.ContentProvider
import com.apptransmissor.app.data.model.MediaCategory
import com.apptransmissor.app.data.model.MediaItem

/**
 * Provedor de conteúdo apontado por uma extensão (URL de um catálogo JSON).
 *
 * Cada extensão ativada vira um [ContentProvider] comum, então a Home não faz
 * distinção entre o catálogo embutido e os catálogos externos.
 */
class RemoteCatalogProvider(
    private val info: ExtensionInfo
) : ContentProvider {

    override val id: String = "ext-${info.id}"
    override val name: String = info.name

    override suspend fun categories(): List<MediaCategory> =
        ExtensionLoader.load(info).categories

    override suspend fun allItems(): List<MediaItem> = categories().flatMap { it.items }
}
