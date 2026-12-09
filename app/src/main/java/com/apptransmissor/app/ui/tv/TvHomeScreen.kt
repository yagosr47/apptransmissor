package com.apptransmissor.app.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.apptransmissor.app.R
import com.apptransmissor.app.content.CatalogRepository
import com.apptransmissor.app.core.ui.focus.LocalTvCursorController
import com.apptransmissor.app.core.ui.focus.TvCursorController
import com.apptransmissor.app.core.ui.focus.tvCursorTarget
import com.apptransmissor.app.core.ui.focus.tvFocus
import com.apptransmissor.app.core.util.NetworkUtils
import com.apptransmissor.app.data.model.MediaItem
import com.apptransmissor.app.data.repository.FavoritesRepository
import com.apptransmissor.app.transmit.CastConstants
import com.apptransmissor.app.ui.common.PosterImage

/**
 * Tela inicial da TV: 100% navegável por D-Pad (e pelo cursor virtual).
 *
 *  - Abas: Início (banner em destaque + carrosséis por categoria), Extensões e
 *    Transmitir;
 *  - O catálogo vem do [CatalogRepository] (provedor embutido + extensões).
 */
@Composable
fun TvHomeScreen(
    onOpenDetail: (String) -> Unit,
    onPlay: (String, String?, Int) -> Unit
) {
    val state by CatalogRepository.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { CatalogRepository.refresh() }

    var tab by remember { mutableIntStateOf(0) }
    val cursor = LocalTvCursorController.current
    val firstTabFocus = remember { FocusRequester() }
    val firstCardFocus = remember { FocusRequester() }

    val tabs = listOf(
        stringResource(R.string.tv_tab_inicio),
        stringResource(R.string.tv_tab_extensoes),
        stringResource(R.string.tv_tab_dispositivos),
        stringResource(R.string.tab_atualizar)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = stringResource(R.string.tv_instrucao),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = "Cursor virtual: as setas movem a bolinha • OK clica • Menu liga/desliga",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            tabs.forEachIndexed { index, label ->
                val modifier = if (cursor != null) {
                    Modifier
                        .tvFocus(focusedScale = 1.05f)
                        .tvCursorTarget(
                            controller = cursor,
                            focusRequester = if (index == 0) firstTabFocus else null,
                            onClick = { tab = index }
                        )
                } else {
                    Modifier
                        .tvFocus(focusedScale = 1.05f)
                        .let { if (index == 0) it.focusRequester(firstTabFocus) else it }
                }
                Button(onClick = { tab = index }, modifier = modifier) {
                    Text(label)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        when (tab) {
            0 -> TvCatalogContent(
                state = state,
                cursor = cursor,
                onOpenDetail = onOpenDetail,
                onPlay = onPlay,
                firstCardFocus = firstCardFocus
            )

            1 -> TvExtensionsScreen()
            2 -> TvCastPanel()
            else -> TvUpdatePanel()
        }
    }

    LaunchedEffect(Unit) { runCatching { firstTabFocus.requestFocus() } }
}

/** Busca + banner em destaque + "Minha lista" + carrosséis por categoria. */
@Composable
private fun TvCatalogContent(
    state: CatalogRepository.State,
    cursor: TvCursorController?,
    onOpenDetail: (String) -> Unit,
    onPlay: (String, String?, Int) -> Unit,
    firstCardFocus: FocusRequester
) {
    val favorites by FavoritesRepository.ids.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    if (state.categories.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.home_carregando),
                    style = MaterialTheme.typography.titleMedium
                )
                state.message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        return
    }

    val allItems = state.categories.flatMap { it.items }.distinctBy { it.id }
    val favoriteItems = allItems.filter { it.id in favorites }
    val featured = state.categories.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()
    val firstCategoryId = state.categories.firstOrNull()?.id

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.buscar_hint)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        )

        if (query.isNotBlank()) {
            val results = CatalogRepository.filter(state.categories, query)
            if (results.isEmpty()) {
                Text(
                    text = stringResource(R.string.buscar_nenhum, query),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    results.forEach { category ->
                        item(key = "search-${category.id}") {
                            TvCategorySection(
                                title = category.title,
                                subtitle = category.subtitle,
                                sectionItems = category.items,
                                cursor = cursor,
                                onOpenDetail = onOpenDetail
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (featured != null) {
                    item(key = "featured") {
                        TvFeaturedBanner(
                            item = featured,
                            cursor = cursor,
                            onOpenDetail = onOpenDetail,
                            onPlay = onPlay
                        )
                    }
                }

                if (favoriteItems.isNotEmpty()) {
                    item(key = "favorites") {
                        TvCategorySection(
                            title = stringResource(R.string.minha_lista),
                            subtitle = null,
                            sectionItems = favoriteItems,
                            cursor = cursor,
                            onOpenDetail = onOpenDetail
                        )
                    }
                }

                state.categories.forEach { category ->
                    item(key = category.id) {
                        TvCategorySection(
                            title = category.title,
                            subtitle = category.subtitle,
                            sectionItems = category.items,
                            cursor = cursor,
                            onOpenDetail = onOpenDetail,
                            firstCardFocus = if (category.id == firstCategoryId) firstCardFocus else null
                        )
                    }
                }
            }
        }
    }
}

/** Faixa com título + carrossel horizontal. */
@Composable
private fun TvCategorySection(
    title: String,
    subtitle: String?,
    sectionItems: List<MediaItem>,
    cursor: TvCursorController?,
    onOpenDetail: (String) -> Unit,
    firstCardFocus: FocusRequester? = null
) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            items(sectionItems, key = { it.id }) { item ->
                val isFirst = sectionItems.firstOrNull()?.id == item.id
                val modifier = if (cursor != null) {
                    Modifier.tvCursorTarget(
                        controller = cursor,
                        focusRequester = firstCardFocus?.takeIf { isFirst },
                        onClick = { onOpenDetail(item.id) }
                    )
                } else {
                    Modifier.let {
                        if (isFirst && firstCardFocus != null) it.focusRequester(firstCardFocus) else it
                    }
                }
                TvMediaCard(
                    item = item,
                    onClick = { onOpenDetail(item.id) },
                    modifier = modifier
                )
            }
        }
    }
}

/** Banner grande do conteúdo em destaque. */
@Composable
private fun TvFeaturedBanner(
    item: MediaItem,
    cursor: TvCursorController?,
    onOpenDetail: (String) -> Unit,
    onPlay: (String, String?, Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
        ) {
            PosterImage(
                url = item.backdropUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.tv_destaque),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge
        )
        Text(item.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "${item.genre} • ${item.year} • ${item.rating}",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.description,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { onPlay(item.id, null, 0) },
                modifier = cursor?.let { c ->
                    Modifier.tvFocus().tvCursorTarget(c) { onPlay(item.id, null, 0) }
                } ?: Modifier.tvFocus()
            ) {
                Text(stringResource(R.string.home_reproduzir))
            }
            Button(
                onClick = { onOpenDetail(item.id) },
                modifier = cursor?.let { c ->
                    Modifier.tvFocus().tvCursorTarget(c) { onOpenDetail(item.id) }
                } ?: Modifier.tvFocus()
            ) {
                Text(stringResource(R.string.home_detalhes))
            }
        }
    }
}

/** Card de catálogo (capa + título), focável e clicável pelo cursor. */
@Composable
fun TvMediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.width(180.dp),
        scale = CardDefaults.scale(focusedScale = 1.08f),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(3.dp, Color(0xFFFF668F)),
                shape = RoundedCornerShape(12.dp)
            )
        )
    ) {
        Column {
            PosterImage(
                url = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp
                )
            )
            Text(
                text = "${item.genre} • ${item.year}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = 12.dp, end = 12.dp, bottom = 12.dp
                )
            )
        }
    }
}

/** Painel "Transmitir" (receptor local). */
@Composable
private fun TvCastPanel() {
    val context = LocalContext.current
    val ip = remember { NetworkUtils.localIpAddress(context) }
    Column {
        Text(stringResource(R.string.tv_receptor_ativo), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Receptor local ws://0.0.0.0:${CastConstants.LOCAL_PORT}\n" +
                "Anunciado na rede como _apptransmissor._tcp.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "No celular, abra o AppTransmissor, toque em Transmitir e escolha esta TV. " +
                "A TV baixa e reproduz o vídeo direto da fonte, em 1080p/4K.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Se a TV não aparecer na lista do celular, use este IP: " +
                "${ip ?: "—"} (porta ${CastConstants.LOCAL_PORT})",
            style = MaterialTheme.typography.titleSmall
        )
    }
}
