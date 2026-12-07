package com.erkamyazilim.gecit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF17504A)
val BrandLight = Color(0xFF2E6E66)
val Accent = Color(0xFF5DCAA5)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    secondary = BrandLight,
    tertiary = Accent,
)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF04342C),
    secondary = Accent,
    tertiary = Accent,
)

@Composable
fun GecitTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
