package org.swarmos.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = SlateBackgroundDark,
    primaryContainer = DeepCyan,
    onPrimaryContainer = LightCyan,
    secondary = CyberIndigo,
    onSecondary = SlateBackgroundDark,
    secondaryContainer = DeepIndigo,
    onSecondaryContainer = LightIndigo,
    tertiary = EmeraldSuccess,
    onTertiary = SlateBackgroundDark,
    background = SlateBackgroundDark,
    onBackground = SlateTextPrimaryDark,
    surface = SlateSurfaceDark,
    onSurface = SlateTextPrimaryDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = SlateTextSecondaryDark,
    outline = SlateBorderDark,
    error = RoseError,
    onError = SlateBackgroundDark
)

private val LightColorScheme = lightColorScheme(
    primary = DarkCyan,
    onPrimary = SlateSurfaceLight,
    primaryContainer = LightCyan,
    onPrimaryContainer = DeepCyan,
    secondary = DarkIndigo,
    onSecondary = SlateSurfaceLight,
    secondaryContainer = LightIndigo,
    onSecondaryContainer = DeepIndigo,
    tertiary = DarkEmerald,
    onTertiary = SlateSurfaceLight,
    background = SlateBackgroundLight,
    onBackground = SlateTextPrimaryLight,
    surface = SlateSurfaceLight,
    onSurface = SlateTextPrimaryLight,
    surfaceVariant = SlateSurfaceVariantLight,
    onSurfaceVariant = SlateTextSecondaryLight,
    outline = SlateBorderLight,
    error = DarkRose,
    onError = SlateSurfaceLight
)

val MaterialTheme.swarmColors: SwarmExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSwarmColors.current

@Composable
fun SwarmOSTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val extendedColors = if (darkTheme) {
        SwarmExtendedColors(
            statusQueued = SlateTextMutedDark,
            statusOffered = AmberWarning,
            statusRunning = ElectricCyan,
            statusSucceeded = EmeraldSuccess,
            statusFailed = RoseError,
            statusSimulated = VioletSimulated,
            airgapSecured = EmeraldSuccess,
            airgapWarning = AmberWarning,
            verifiedBadge = ElectricCyan,
            cardGlow = ElectricCyan.copy(alpha = 0.12f),
            codeBackground = SlateSurfaceVariantDark,
            codeText = ElectricCyan
        )
    } else {
        SwarmExtendedColors(
            statusQueued = SlateTextMutedLight,
            statusOffered = DarkAmber,
            statusRunning = DarkCyan,
            statusSucceeded = DarkEmerald,
            statusFailed = DarkRose,
            statusSimulated = DarkViolet,
            airgapSecured = DarkEmerald,
            airgapWarning = DarkAmber,
            verifiedBadge = DarkCyan,
            cardGlow = DarkCyan.copy(alpha = 0.08f),
            codeBackground = SlateSurfaceVariantLight,
            codeText = DarkCyan
        )
    }

    CompositionLocalProvider(LocalSwarmColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SwarmTypography,
            shapes = SwarmShapes,
            content = content
        )
    }
}
