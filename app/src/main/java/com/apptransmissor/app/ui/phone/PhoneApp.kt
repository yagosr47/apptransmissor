package com.apptransmissor.app.ui.phone

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.apptransmissor.app.R

object Routes {
    const val HOME = "home"
    const val CATALOG = "catalog"
    const val CAST = "cast"
    const val EXTENSIONS = "extensions"
    const val SETTINGS = "settings"

    const val DETAIL = "detail/{mediaId}"
    const val PLAYER = "player/{mediaId}?episodeId={episodeId}&sourceIndex={sourceIndex}"

    fun detail(mediaId: String) = "detail/$mediaId"

    fun player(mediaId: String, episodeId: String?, sourceIndex: Int): String =
        "player/$mediaId?episodeId=${episodeId ?: "none"}&sourceIndex=$sourceIndex"
}

/** Navegação do celular: barra inferior + NavHost. */
@Composable
fun PhoneApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topLevel = setOf(Routes.HOME, Routes.CATALOG, Routes.CAST, Routes.EXTENSIONS, Routes.SETTINGS)

    Scaffold(
        bottomBar = {
            if (currentRoute in topLevel) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.HOME,
                        onClick = { navController.navigateTop(Routes.HOME) },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_inicio)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.CATALOG,
                        onClick = { navController.navigateTop(Routes.CATALOG) },
                        icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_catalogo)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.CAST,
                        onClick = { navController.navigateTop(Routes.CAST) },
                        icon = { Icon(Icons.Filled.LiveTv, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_transmitir)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.EXTENSIONS,
                        onClick = { navController.navigateTop(Routes.EXTENSIONS) },
                        icon = { Icon(Icons.Filled.Extension, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_extensoes)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = { navController.navigateTop(Routes.SETTINGS) },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_ajustes)) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.HOME) {
                PhoneHomeScreen(
                    onOpen = { navController.navigate(Routes.detail(it)) },
                    onPlay = { id, episodeId, source ->
                        navController.navigate(Routes.player(id, episodeId, source))
                    }
                )
            }

            composable(Routes.CATALOG) {
                PhoneCatalogScreen(onOpen = { navController.navigate(Routes.detail(it)) })
            }

            composable(Routes.CAST) {
                PhoneCastScreen()
            }

            composable(Routes.EXTENSIONS) {
                PhoneExtensionsScreen()
            }

            composable(Routes.SETTINGS) {
                PhoneSettingsScreen()
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("mediaId") { type = NavType.StringType })
            ) { entry ->
                val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                PhoneDetailScreen(
                    mediaId = mediaId,
                    onBack = { navController.popBackStack() },
                    onPlay = { episodeId, sourceIndex ->
                        navController.navigate(Routes.player(mediaId, episodeId, sourceIndex))
                    }
                )
            }

            composable(
                route = Routes.PLAYER,
                arguments = listOf(
                    navArgument("mediaId") { type = NavType.StringType },
                    navArgument("episodeId") { type = NavType.StringType; defaultValue = "none" },
                    navArgument("sourceIndex") { type = NavType.IntType; defaultValue = 0 }
                )
            ) { entry ->
                val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                val episodeId = entry.arguments?.getString("episodeId")?.takeIf { it != "none" }
                val sourceIndex = entry.arguments?.getInt("sourceIndex") ?: 0
                PhonePlayerScreen(
                    mediaId = mediaId,
                    episodeId = episodeId,
                    sourceIndex = sourceIndex,
                    onBack = { navController.popBackStack() },
                    onPlayNextEpisode = { nextId ->
                        navController.navigate(Routes.player(mediaId, nextId, 0))
                    }
                )
            }
        }
    }
}

private fun androidx.navigation.NavHostController.navigateTop(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
