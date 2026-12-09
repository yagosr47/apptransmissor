package com.apptransmissor.app.content.extension

/**
 * Extensão cadastrada no aparelho (o usuário cola a URL de um manifesto).
 *
 * A URL aponta para um JSON que descreve o provedor e o catálogo. Veja
 * [ExtensionLoader] para o formato aceito.
 */
data class ExtensionInfo(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val lastUpdated: Long = 0L,
    val itemCount: Int = 0
)

/**
 * Manifesto de um provedor externo, como lido do JSON.
 *
 * Formatos aceitos:
 *  1. manifesto com `catalogUrl` (o catálogo é buscado em outro endereço);
 *  2. manifesto com `categories` embutidas;
 *  3. catálogo direto: `{ "categories": [ ... ] }` ou `{ "items": [ ... ] }`;
 *  4. **manifesto Stremio** (`manifest.json`): detectado pela presença de
 *     `catalogs`; as faixas são montadas buscando `catalog/{tipo}/{id}.json`.
 */
data class ExtensionManifest(
    val id: String,
    val name: String,
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val catalogUrl: String? = null,
    val posterBase: String = "",
    val categories: List<ExtensionCategoryDto> = emptyList(),
    /** `true` quando o JSON segue o padrão Stremio (`manifest.json`). */
    val isStremio: Boolean = false,
    /** Faixas declaradas em `catalogs` (padrão Stremio). */
    val stremioCatalogs: List<StremioCatalogDto> = emptyList(),
    /** Tipos de conteúdo do addon (`movie`, `series`, `anime`, ...). */
    val stremioTypes: List<String> = emptyList()
)

/** Faixa de um manifesto no padrão Stremio. */
data class StremioCatalogDto(
    val type: String,
    val id: String,
    val name: String
)

/** Categoria de um manifesto externo (DTO de parsing). */
data class ExtensionCategoryDto(
    val id: String,
    val title: String,
    val items: List<ExtensionItemDto>
)

/** Item de um manifesto externo (DTO de parsing). */
data class ExtensionItemDto(
    val id: String,
    val title: String,
    val description: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val genre: String,
    val year: Int,
    val rating: String,
    val isSeries: Boolean,
    val sources: List<ExtensionSourceDto>,
    val subtitles: List<ExtensionSubtitleDto>,
    val episodes: List<ExtensionEpisodeDto>,
    val durationMs: Long
)

data class ExtensionSourceDto(
    val url: String,
    val mimeType: String,
    val label: String
)

data class ExtensionSubtitleDto(
    val url: String,
    val language: String,
    val label: String,
    val mimeType: String
)

data class ExtensionEpisodeDto(
    val id: String,
    val number: Int,
    val title: String,
    val description: String,
    val posterUrl: String?,
    val sources: List<ExtensionSourceDto>,
    val subtitles: List<ExtensionSubtitleDto>,
    val durationMs: Long
)
