package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val KooraDarkColorScheme = darkColorScheme(
    primary = EmeraldFloodlight,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldFloodlight,
    secondary = BroadcastAmber,
    onSecondary = PitchObsidian,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = BroadcastAmber,
    tertiary = LiveCrimson,
    onTertiary = CrispWhite,
    tertiaryContainer = LiveCrimsonContainer,
    onTertiaryContainer = LiveCrimson,
    background = PitchObsidian,
    onBackground = CrispWhite,
    surface = PitchDeep,
    onSurface = CrispWhite,
    surfaceVariant = TurfCard,
    onSurfaceVariant = SageSecondary,
    surfaceContainerLowest = PitchObsidian,
    surfaceContainerLow = PitchDeep,
    surfaceContainer = TurfSurface,
    surfaceContainerHigh = TurfCard,
    surfaceContainerHighest = TurfCardElevated,
    outline = TurfOutline,
    outlineVariant = TurfOutlineSubtle,
    error = LiveCrimson,
    onError = CrispWhite,
    errorContainer = LiveCrimsonContainer,
    onErrorContainer = CrispWhite
)

private val KooraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KooraLiveTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = KooraDarkColorScheme,
            typography = KooraTypography,
            shapes = KooraShapes,
            content = content
        )
    }
}
