package org.swarmos.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Primary Brand Colors (NodeMeld Palette)
val BrandCyan = Color(0xFF4FD6C5)
val DarkCyan = Color(0xFF0D9488)
val DeepCyan = Color(0xFF134E4A)
val LightCyan = Color(0xFFCCFBF1)

val BrandIndigo = Color(0xFF818CF8)
val DarkIndigo = Color(0xFF4F46E5)
val DeepIndigo = Color(0xFF312E81)
val LightIndigo = Color(0xFFC7D2FE)

val EmeraldSuccess = Color(0xFF34D399)
val DarkEmerald = Color(0xFF059669)
val DeepEmerald = Color(0xFF064E3B)
val LightEmerald = Color(0xFFA7F3D0)

val AmberWarning = Color(0xFFFBBF24)
val DarkAmber = Color(0xFFD97706)
val DeepAmber = Color(0xFF78350F)
val LightAmber = Color(0xFFFEF3C7)

val RoseError = Color(0xFFF87171)
val DarkRose = Color(0xFFDC2626)
val DeepRose = Color(0xFF7F1D1D)
val LightRose = Color(0xFFFEE2E2)

val VioletSimulated = Color(0xFFA78BFA)
val DarkViolet = Color(0xFF7C3AED)
val DeepViolet = Color(0xFF4C1D95)
val LightViolet = Color(0xFFEDE9FE)

// Dark Theme Surfaces
val SlateBackgroundDark = Color(0xFF101A24)
val SlateSurfaceDark = Color(0xFF16222F)
val SlateSurfaceVariantDark = Color(0xFF1E2D3D)
val SlateBorderDark = Color(0xFF2B3E50)
val SlateTextPrimaryDark = Color(0xFFF9FAFB)
val SlateTextSecondaryDark = Color(0xFFB9C6D0)
val SlateTextMutedDark = Color(0xFF7C8D9B)

// Light Theme Surfaces
val SlateBackgroundLight = Color(0xFFF8FAFC)
val SlateSurfaceLight = Color(0xFFFFFFFF)
val SlateSurfaceVariantLight = Color(0xFFF1F5F9)
val SlateBorderLight = Color(0xFFE2E8F0)
val SlateTextPrimaryLight = Color(0xFF0F172A)
val SlateTextSecondaryLight = Color(0xFF475569)
val SlateTextMutedLight = Color(0xFF94A3B8)

/**
 * Extended semantic color palette for NodeMeld operational and research states.
 */
@Immutable
data class SwarmExtendedColors(
    val statusQueued: Color = Color(0xFF94A3B8),
    val statusOffered: Color = AmberWarning,
    val statusRunning: Color = BrandCyan,
    val statusSucceeded: Color = EmeraldSuccess,
    val statusFailed: Color = RoseError,
    val statusSimulated: Color = VioletSimulated,
    val airgapSecured: Color = EmeraldSuccess,
    val airgapWarning: Color = AmberWarning,
    val verifiedBadge: Color = BrandCyan,
    val cardGlow: Color = BrandCyan.copy(alpha = 0.15f),
    val codeBackground: Color = Color(0xFF0F172A),
    val codeText: Color = BrandCyan
)

val LocalSwarmColors = staticCompositionLocalOf { SwarmExtendedColors() }
