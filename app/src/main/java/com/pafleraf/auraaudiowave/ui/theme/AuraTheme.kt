package com.pafleraf.auraaudiowave.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val AuraObsidian = Color(0xFF090A0F)
val AuraSurface = Color(0xFF121624)
val AuraSurfaceVariant = Color(0xFF1B2236)
val AuraCyan = Color(0xFF38BDF8)
val AuraViolet = Color(0xFF818CF8)
val AuraTextPrimary = Color(0xFFF8FAFC)
val AuraTextSecondary = Color(0xFF94A3B8)

private val AuraDarkColors = darkColorScheme(
    primary = AuraCyan,
    secondary = AuraViolet,
    background = AuraObsidian,
    surface = AuraSurface,
    surfaceVariant = AuraSurfaceVariant,
    onPrimary = Color(0xFF04131E),
    onBackground = AuraTextPrimary,
    onSurface = AuraTextPrimary,
    onSurfaceVariant = AuraTextSecondary,
)

@Composable
fun AuraAudioWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkColors,
        content = content,
    )
}

@Composable
fun AuraAmbientBackground(
    modifier: Modifier = Modifier,
    accentPrimary: Color = AuraCyan,
    accentSecondary: Color = AuraViolet,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuraObsidian)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accentPrimary.copy(alpha = 0.24f),
                        accentSecondary.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(320f, 220f),
                    radius = 900f,
                ),
            ),
        content = content,
    )
}
