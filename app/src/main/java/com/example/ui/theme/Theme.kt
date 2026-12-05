package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ReelVaultDarkColorScheme = darkColorScheme(
    primary = StudioCrimson,
    onPrimary = StudioWhite,
    primaryContainer = SignalRedContainer,
    onPrimaryContainer = SignalRedOnContainer,
    secondary = AmberStandby,
    onSecondary = ObsidianVoid,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberStandby,
    tertiary = EmeraldVerified,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldVerified,
    background = ObsidianVoid,
    onBackground = StudioWhite,
    surface = StudioSlate,
    onSurface = StudioWhite,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = CoolAsh,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = StudioSlate,
    surfaceContainer = ElevatedGraphite,
    surfaceContainerHigh = SurfaceHighlight,
    surfaceContainerHighest = Color(0xFF2D323E),
    outline = SubtleOutline,
    outlineVariant = HairlineBorder,
    error = CoralAlert,
    onError = ObsidianVoid,
    errorContainer = CoralContainer,
    onErrorContainer = SignalRedOnContainer
)

private val ReelVaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReelVaultTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalVaultColors provides VaultExtendedColors()) {
        MaterialTheme(
            colorScheme = ReelVaultDarkColorScheme,
            typography = ReelVaultTypography,
            shapes = ReelVaultShapes,
            content = content
        )
    }
}
