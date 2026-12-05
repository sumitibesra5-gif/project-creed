package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ObsidianAnimusColorScheme = darkColorScheme(
    primary = CrimsonBlade,
    onPrimary = ParchmentWhite,
    primaryContainer = CrimsonDeep,
    onPrimaryContainer = ParchmentWhite,
    secondary = AnimusCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = ElevatedSteel,
    onSecondaryContainer = ParchmentWhite,
    tertiary = AmberWarn,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = ParchmentWhite,
    surface = CharcoalSurface,
    onSurface = ParchmentWhite,
    surfaceVariant = ElevatedSteel,
    onSurfaceVariant = SlateMuted,
    outline = BorderSteel,
    error = CrimsonGlow,
    onError = ParchmentWhite
)

private val TacticalShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BloodlinesPspTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObsidianAnimusColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
