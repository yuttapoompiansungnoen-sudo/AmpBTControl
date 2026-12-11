package com.ampbt.control.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0D1017)
val SurfaceDark = Color(0xFF161B26)
val SurfaceVariantDark = Color(0xFF1F2636)
val CyanZk = Color(0xFF00E5FF)
val AmberGem = Color(0xFFFFB300)
val GreenConnected = Color(0xFF00E676)
val RedAlert = Color(0xFFFF5252)
val TextPrimary = Color(0xFFF2F5FA)
val TextSecondary = Color(0xFF9AA5B8)

private val AmpColorScheme = darkColorScheme(
    primary = CyanZk,
    onPrimary = Color(0xFF001F26),
    secondary = AmberGem,
    onSecondary = Color(0xFF261900),
    tertiary = GreenConnected,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondary,
    error = RedAlert
)

@Composable
fun AmpBTControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmpColorScheme,
        content = content
    )
}
