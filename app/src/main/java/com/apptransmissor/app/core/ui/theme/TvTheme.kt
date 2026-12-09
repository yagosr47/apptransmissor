package com.apptransmissor.app.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/**
 * Tema da TV (androidx.tv.material3) — TV é sempre escura, com alto contraste
 * para visualização a 3 metros e cantos otimizados para o sofá.
 */
@Composable
fun TvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFFF668F),
            onPrimary = Color(0xFF5E0B25),
            primaryContainer = Color(0xFF7D0030),
            onPrimaryContainer = Color(0xFFFFD9E1),
            secondary = Color(0xFFE5B3BE),
            onSecondary = Color(0xFF44292F),
            background = Color(0xFF0E0E12),
            onBackground = Color(0xFFF7E9EC),
            surface = Color(0xFF16161C),
            onSurface = Color(0xFFF7E9EC),
            surfaceVariant = Color(0xFF2A2A33),
            onSurfaceVariant = Color(0xFFDCA1AB),
            border = Color(0xFF51444A),
            borderVariant = Color(0xFF383036),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005)
        ),
        content = content
    )
}
