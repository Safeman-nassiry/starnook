package com.starnook.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.starnook.app.domain.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = StarNookPrimaryLight,
    onPrimary = StarNookOnPrimaryLight,
    primaryContainer = StarNookPrimaryContainerLight,
    onPrimaryContainer = StarNookOnPrimaryContainerLight,
    secondary = StarNookSecondaryLight,
    onSecondary = StarNookOnSecondaryLight,
    secondaryContainer = StarNookSecondaryContainerLight,
    onSecondaryContainer = StarNookOnSecondaryContainerLight,
    tertiary = StarNookTertiaryLight,
    onTertiary = StarNookOnTertiaryLight,
    tertiaryContainer = StarNookTertiaryContainerLight,
    onTertiaryContainer = StarNookOnTertiaryContainerLight,
    background = StarNookBgLight,
    onBackground = StarNookOnSurfaceLight,
    surface = StarNookSurfaceLight,
    onSurface = StarNookOnSurfaceLight,
    surfaceVariant = StarNookSurfaceVariantLight,
    onSurfaceVariant = StarNookOnSurfaceVariantLight,
    outline = StarNookOutlineLight,
    outlineVariant = StarNookOutlineLight,
    error = StarNookErrorLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = StarNookPrimaryDark,
    onPrimary = StarNookOnPrimaryDark,
    primaryContainer = StarNookPrimaryContainerDark,
    onPrimaryContainer = StarNookOnPrimaryContainerDark,
    secondary = StarNookSecondaryDark,
    onSecondary = StarNookOnSecondaryDark,
    secondaryContainer = StarNookSecondaryContainerDark,
    onSecondaryContainer = StarNookOnSecondaryContainerDark,
    tertiary = StarNookTertiaryDark,
    onTertiary = StarNookOnTertiaryDark,
    tertiaryContainer = StarNookTertiaryContainerDark,
    onTertiaryContainer = StarNookOnTertiaryContainerDark,
    background = StarNookBgDark,
    onBackground = StarNookOnSurfaceDark,
    surface = StarNookSurfaceDark,
    onSurface = StarNookOnSurfaceDark,
    surfaceVariant = StarNookSurfaceVariantDark,
    onSurfaceVariant = StarNookOnSurfaceVariantDark,
    surfaceBright = StarNookSurfaceContainerHighDark,
    surfaceDim = StarNookBgDark,
    surfaceContainerLowest = StarNookBgDark,
    surfaceContainerLow = StarNookSurfaceContainerLowDark,
    surfaceContainer = StarNookSurfaceDark,
    surfaceContainerHigh = StarNookSurfaceContainerHighDark,
    surfaceContainerHighest = StarNookSurfaceContainerHighestDark,
    outline = StarNookOutlineDark,
    outlineVariant = StarNookOutlineVariantDark,
    error = StarNookErrorDark,
)

private val StarNookShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun StarNookTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = StarNookTypography,
        shapes = StarNookShapes,
        content = content,
    )
}
