package com.apptransmissor.app.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Brand = Color(0xFFE5194D)
private val BrandLight = Color(0xFFFF668F)

private val PhoneDarkColors = darkColorScheme(
    primary = BrandLight,
    onPrimary = Color(0xFF5E0B25),
    primaryContainer = Color(0xFF7D0030),
    onPrimaryContainer = Color(0xFFFFD9E1),
    secondary = Color(0xFFB3003C),
    background = Color(0xFF0E0E12),
    onBackground = Color(0xFFF7E9EC),
    surface = Color(0xFF16161C),
    onSurface = Color(0xFFF7E9EC),
    surfaceVariant = Color(0xFF2A2A33),
    onSurfaceVariant = Color(0xFFDCA1AB),
    outline = Color(0xFF51444A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val PhoneLightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E1),
    onPrimaryContainer = Color(0xFF3D0013),
    secondary = Color(0xFF8C2942),
    background = Color(0xFFFDF8F8),
    onBackground = Color(0xFF201A1B),
    surface = Color.White,
    onSurface = Color(0xFF201A1B),
    surfaceVariant = Color(0xFFF3DDDF),
    onSurfaceVariant = Color(0xFF51444A),
    outline = Color(0xFF837376),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

/** Tema do celular (androidx.compose.material3). */
@Composable
fun PhoneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) PhoneDarkColors else PhoneLightColors,
        content = content
    )
}
