package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = CobaltOnPrimary,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = CobaltOnContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = SlateOnContainer,
    tertiary = VermilionTertiary,
    onTertiary = VermilionOnTertiary,
    tertiaryContainer = VermilionContainer,
    onTertiaryContainer = VermilionOnContainer,
    background = VellumBackground,
    onBackground = InkOnBackground,
    surface = PaperSurface,
    onSurface = InkOnSurface,
    surfaceVariant = DraftingSurfaceVariant,
    onSurfaceVariant = MutedInkOnSurfaceVariant,
    outline = OutlineSubtle,
    outlineVariant = OutlineSoft
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = CobaltOnPrimaryDark,
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = CobaltOnContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = SlateOnContainerDark,
    tertiary = VermilionTertiaryDark,
    onTertiary = VermilionOnTertiaryDark,
    tertiaryContainer = VermilionContainerDark,
    onTertiaryContainer = VermilionOnContainerDark,
    background = StudioDarkBackground,
    onBackground = StudioDarkOnSurface,
    surface = StudioDarkSurface,
    onSurface = StudioDarkOnSurface,
    surfaceVariant = StudioDarkSurfaceVariant,
    onSurfaceVariant = StudioDarkOnSurfaceVariant,
    outline = StudioDarkOutline,
    outlineVariant = StudioDarkSurfaceVariant
)

val SheetCraftShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun SheetCraftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Use intentional Drafting Atelier palette consistently so rulers, cobalt guides, and vellum tones stay harmonious
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SheetCraftShapes,
        content = content
    )
}
