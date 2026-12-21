package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.model.HudColorTheme

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = OnArcCyan,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyan,
    secondary = StarkAmber,
    onSecondary = OnStarkAmber,
    secondaryContainer = StarkAmberContainer,
    onSecondaryContainer = StarkAmber,
    tertiary = NeuralMint,
    onTertiary = OnArcCyan,
    tertiaryContainer = NeuralMintContainer,
    onTertiaryContainer = NeuralMint,
    error = AlertCoral,
    onError = TextPrimary,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral,
    background = HudBackground,
    onBackground = TextPrimary,
    surface = HudSurface,
    onSurface = TextPrimary,
    surfaceVariant = HudSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = HudBackground,
    surfaceContainerLow = HudSurface,
    surfaceContainer = HudSurfaceElevated,
    surfaceContainerHigh = HudSurfaceBright,
    outline = HudOutline,
    outlineVariant = HudOutlineSubtle
)

private val StarkGoldColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = OnStarkAmber,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldPrimary,
    secondary = GoldSecondary,
    onSecondary = TextPrimary,
    secondaryContainer = GoldSecondaryContainer,
    onSecondaryContainer = GoldSecondary,
    tertiary = NeuralMint,
    onTertiary = OnArcCyan,
    tertiaryContainer = NeuralMintContainer,
    onTertiaryContainer = NeuralMint,
    error = AlertCoral,
    onError = TextPrimary,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral,
    background = GoldBackground,
    onBackground = TextPrimary,
    surface = GoldSurface,
    onSurface = TextPrimary,
    surfaceVariant = GoldSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = GoldBackground,
    surfaceContainerLow = GoldSurface,
    surfaceContainer = GoldSurfaceElevated,
    surfaceContainerHigh = GoldSurfaceBright,
    outline = GoldOutline,
    outlineVariant = GoldOutlineSubtle
)

private val QuantumVioletColorScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = OnArcCyan,
    primaryContainer = VioletContainer,
    onPrimaryContainer = VioletPrimary,
    secondary = VioletSecondary,
    onSecondary = OnArcCyan,
    secondaryContainer = VioletSecondaryContainer,
    onSecondaryContainer = VioletSecondary,
    tertiary = NeuralMint,
    onTertiary = OnArcCyan,
    tertiaryContainer = NeuralMintContainer,
    onTertiaryContainer = NeuralMint,
    error = AlertCoral,
    onError = TextPrimary,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral,
    background = VioletBackground,
    onBackground = TextPrimary,
    surface = VioletSurface,
    onSurface = TextPrimary,
    surfaceVariant = VioletSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VioletBackground,
    surfaceContainerLow = VioletSurface,
    surfaceContainer = VioletSurfaceElevated,
    surfaceContainerHigh = VioletSurfaceBright,
    outline = VioletOutline,
    outlineVariant = VioletOutlineSubtle
)

private val MatrixMintColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = OnArcCyan,
    primaryContainer = MintContainer,
    onPrimaryContainer = MintPrimary,
    secondary = MintSecondary,
    onSecondary = OnArcCyan,
    secondaryContainer = MintSecondaryContainer,
    onSecondaryContainer = MintSecondary,
    tertiary = StarkAmber,
    onTertiary = OnStarkAmber,
    tertiaryContainer = StarkAmberContainer,
    onTertiaryContainer = StarkAmber,
    error = AlertCoral,
    onError = TextPrimary,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral,
    background = MintBackground,
    onBackground = TextPrimary,
    surface = MintSurface,
    onSurface = TextPrimary,
    surfaceVariant = MintSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = MintBackground,
    surfaceContainerLow = MintSurface,
    surfaceContainer = MintSurfaceElevated,
    surfaceContainerHigh = MintSurfaceBright,
    outline = MintOutline,
    outlineVariant = MintOutlineSubtle
)

private val JarvisLightColorScheme = lightColorScheme(
    primary = LightArcCyan,
    onPrimary = LightHudSurface,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyan,
    secondary = LightStarkAmber,
    onSecondary = LightHudSurface,
    secondaryContainer = StarkAmberContainer,
    onSecondaryContainer = StarkAmber,
    background = LightHudBackground,
    onBackground = LightTextPrimary,
    surface = LightHudSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightHudSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = HudOutline
)

val JarvisShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(7.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
    extraLarge = CutCornerShape(18.dp)
)

@Composable
fun JarvisAiTheme(
    darkTheme: Boolean = true,
    hudTheme: HudColorTheme = HudColorTheme.CYBER_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme: ColorScheme = if (!darkTheme) {
        JarvisLightColorScheme
    } else {
        when (hudTheme) {
            HudColorTheme.CYBER_CYAN -> JarvisDarkColorScheme
            HudColorTheme.STARK_GOLD -> StarkGoldColorScheme
            HudColorTheme.QUANTUM_VIOLET -> QuantumVioletColorScheme
            HudColorTheme.MATRIX_MINT -> MatrixMintColorScheme
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
