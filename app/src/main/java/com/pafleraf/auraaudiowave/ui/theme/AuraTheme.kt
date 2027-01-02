package com.pafleraf.auraaudiowave.ui.theme

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pafleraf.auraaudiowave.core.domain.PlaybackDomain
import com.pafleraf.auraaudiowave.core.models.NightDimSettings
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import java.time.LocalTime

val AuraObsidian = Color(0xFF090A0F)
val AuraSurface = Color(0xFF121624)
val AuraSurfaceContainerHigh = Color(0xFF1B2236)
val AuraCyan = Color(0xFF38BDF8)
val AuraCyanContainer = Color(0xFF0C4A6E)
val AuraViolet = Color(0xFFA78BFA)
val AuraVioletContainer = Color(0xFF3B1F6E)
val AuraTextPrimary = Color(0xFFF8FAFC)
val AuraTextSecondary = Color(0xFF94A3B8)

val AuraDarkFallbackColors = darkColorScheme(
    primary = AuraCyan,
    onPrimary = Color(0xFF04131E),
    primaryContainer = AuraCyanContainer,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = AuraViolet,
    onSecondary = Color(0xFF1B0B3B),
    secondaryContainer = AuraVioletContainer,
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFF34D399),
    background = AuraObsidian,
    onBackground = AuraTextPrimary,
    surface = AuraSurface,
    onSurface = AuraTextPrimary,
    surfaceVariant = AuraSurfaceContainerHigh,
    onSurfaceVariant = AuraTextSecondary,
)

private val AuraLightFallbackColors = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF6D28D9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF3B1F6E),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
)

private val AuraExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuraAudioWaveTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    nightDim: NightDimSettings = NightDimSettings(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveTheme = PlaybackDomain.computeEffectiveThemeState(
        themeMode = themeMode,
        systemPrefersDark = systemDark,
        nightDim = nightDim,
        currentHour = LocalTime.now().hour,
    )
    val context = LocalContext.current

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (effectiveTheme.isDarkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }

        effectiveTheme.isDarkTheme -> AuraDarkFallbackColors
        else -> AuraLightFallbackColors
    }

    val colorScheme = if (effectiveTheme.isPureOledActive) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color(0xFF08090C),
        )
    } else {
        baseScheme
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = AuraExpressiveShapes,
        content = content,
    )
}

@Composable
fun AuraAmbientBackground(
    modifier: Modifier = Modifier,
    baseColor: Color = MaterialTheme.colorScheme.background,
    accentPrimary: Color = MaterialTheme.colorScheme.primary,
    accentSecondary: Color = MaterialTheme.colorScheme.secondary,
    animatePulse: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val pulseState: State<Float> = if (animatePulse) {
        val transition = rememberInfiniteTransition(label = "auraAmbient")
        transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "auraPulse",
        )
    } else {
        rememberUpdatedState(1f)
    }
    val primaryAlpha = if (animatePulse) 0.28f else 0.21f
    val secondaryAlpha = if (animatePulse) 0.16f else 0.10f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
            .drawBehind {
                val radiusScale = pulseState.value
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentPrimary.copy(alpha = primaryAlpha),
                            accentSecondary.copy(alpha = secondaryAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(340f, 240f),
                        radius = 960f * radiusScale,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentSecondary.copy(alpha = secondaryAlpha * 0.8f),
                            Color.Transparent,
                        ),
                        center = Offset(980f, 920f),
                        radius = 840f * radiusScale,
                    ),
                )
            },
        content = content,
    )
}
