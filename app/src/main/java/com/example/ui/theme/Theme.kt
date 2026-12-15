package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ReLoopDarkColorScheme = darkColorScheme(
    primary = MintEmeraldDark,
    onPrimary = OnMintEmeraldDark,
    primaryContainer = DeepPineContainer,
    onPrimaryContainer = OnDeepPineContainer,
    secondary = CoralClayDark,
    onSecondary = OnCoralClayDark,
    secondaryContainer = BurntClayContainer,
    onSecondaryContainer = OnBurntClayContainer,
    tertiary = AmberGoldDark,
    onTertiary = OnAmberGoldDark,
    tertiaryContainer = BronzeContainer,
    onTertiaryContainer = OnBronzeContainer,
    background = DeepMossBg,
    onBackground = OffWhiteLinen,
    surface = DarkSurface,
    onSurface = OffWhiteLinen,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = MutedSageInk,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = ColorTokens.DarkElevated,
    outline = DarkOutline,
    outlineVariant = ColorTokens.DarkSubtleOutline,
    error = ErrorCrimson,
    onError = OnErrorCrimson,
    errorContainer = ErrorBlush,
    onErrorContainer = OnErrorBlush
)

private val ReLoopLightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = OnForestEmerald,
    primaryContainer = SageLeaf,
    onPrimaryContainer = OnSageLeaf,
    secondary = TerracottaClay,
    onSecondary = OnTerracottaClay,
    secondaryContainer = ApricotWash,
    onSecondaryContainer = OnApricotWash,
    tertiary = GoldenAmber,
    onTertiary = OnGoldenAmber,
    tertiaryContainer = HoneyGlow,
    onTertiaryContainer = OnHoneyGlow,
    background = WarmLinen,
    onBackground = DeepMossInk,
    surface = CrispCardSurface,
    onSurface = DeepMossInk,
    surfaceVariant = CreamSurface,
    onSurfaceVariant = MutedPineInk,
    surfaceContainerLow = CreamSurface,
    surfaceContainer = SoftStoneSurface,
    surfaceContainerHigh = CrispCardSurface,
    outline = SandOutline,
    outlineVariant = SubtleSandOutline,
    error = ErrorCrimson,
    onError = OnErrorCrimson,
    errorContainer = ErrorBlush,
    onErrorContainer = OnErrorBlush
)

private object ColorTokens {
    val DarkElevated = androidx.compose.ui.graphics.Color(0xFF28352E)
    val DarkSubtleOutline = androidx.compose.ui.graphics.Color(0xFF2B3730)
}

val ReLoopShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ReLoopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ReLoopDarkColorScheme else ReLoopLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ReLoopTypography,
        shapes = ReLoopShapes,
        content = content
    )
}
