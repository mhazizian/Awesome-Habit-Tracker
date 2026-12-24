package com.example.habits

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LightColors = lightColorScheme().saffron(
    background = Color(0xFFFFF9F1),
    text = Color(0xFF231A10),
    muted = Color(0xFF6B5D4D),
    divider = Color(0xFFEEE1D1),
    primary = Color(0xFF8F5200),
    onPrimary = Color(0xFFFFFFFF),
    container = Color(0xFFFFDDB5),
    onContainer = Color(0xFF432500),
).copy(
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDDD6),
    onErrorContainer = Color(0xFF5C100B),
)

val DarkColors = darkColorScheme().saffron(
    background = Color(0xFF17130D),
    text = Color(0xFFEDE1D4),
    muted = Color(0xFFB3A491),
    divider = Color(0xFF342C22),
    primary = Color(0xFFFFB95F),
    onPrimary = Color(0xFF452B00),
    container = Color(0xFF5C3C08),
    onContainer = Color(0xFFFFDDB5),
).copy(
    // Stronger than the pale pink of the library: it marks what the user wants to avoid.
    error = Color(0xFFFF7566),
    onError = Color(0xFF3A0703),
    errorContainer = Color(0xFF4A1711),
    onErrorContainer = Color(0xFFFFDAD3),
)

/** Spreads the palette in design/design.md over the Material roles, so no default purple shows through. */
private fun ColorScheme.saffron(
    background: Color,
    text: Color,
    muted: Color,
    divider: Color,
    primary: Color,
    onPrimary: Color,
    container: Color,
    onContainer: Color,
) = copy(
    background = background,
    onBackground = text,
    surface = background,
    onSurface = text,
    surfaceVariant = divider,
    onSurfaceVariant = muted,
    surfaceTint = primary,
    surfaceBright = background,
    surfaceDim = background,
    surfaceContainerLowest = background,
    surfaceContainerLow = background,
    surfaceContainer = background,
    surfaceContainerHigh = background,
    surfaceContainerHighest = background,
    // The bar with "Undo".
    inverseSurface = text,
    inverseOnSurface = background,
    inversePrimary = container,
    outline = muted,
    outlineVariant = divider,
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = container,
    onPrimaryContainer = onContainer,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = container,
    onSecondaryContainer = onContainer,
    tertiary = primary,
    onTertiary = onPrimary,
    tertiaryContainer = container,
    onTertiaryContainer = onContainer,
)

@Composable
fun HabitsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
