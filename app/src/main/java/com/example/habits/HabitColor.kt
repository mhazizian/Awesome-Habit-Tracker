package com.example.habits

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * A fixed set that stays readable on both backgrounds, with a tick on it. The stored names are permanent.
 * [SAFFRON] is the colour of the app itself, and of habits without a category.
 */
enum class HabitColor(val light: Color, val dark: Color) {
    SAFFRON(Color(0xFF8F5200), Color(0xFFFFB95F)),
    RED(Color(0xFFB3261E), Color(0xFFFF8A80)),
    PINK(Color(0xFFA8305F), Color(0xFFFF93BE)),
    PURPLE(Color(0xFF7B3FA0), Color(0xFFD59BFF)),
    INDIGO(Color(0xFF4A50B0), Color(0xFFA5A9FF)),
    BLUE(Color(0xFF1B5FA8), Color(0xFF7FB5FF)),
    TEAL(Color(0xFF00696B), Color(0xFF4FD1C5)),
    GREEN(Color(0xFF2E6B2F), Color(0xFF7FCF7A)),
    OLIVE(Color(0xFF636100), Color(0xFFCFC54A)),
    GREY(Color(0xFF5C5F62), Color(0xFFBFC3C7)),
}

/** For something to avoid, red only ever means that it happened, whatever its category. */
fun HabitColor.besideRed(): HabitColor = if (this == HabitColor.RED || this == HabitColor.PINK) HabitColor.GREY else this

/** Suggested for a new category: one that no other category has, if there is any left. */
fun unusedColor(used: Collection<HabitColor>): HabitColor =
    HabitColor.entries.find { it != HabitColor.SAFFRON && it !in used } ?: HabitColor.SAFFRON

/** Everything inside uses the category's colour wherever the app's own colour would be. */
@Composable
fun HabitColorTheme(color: HabitColor, content: @Composable () -> Unit) {
    if (color == HabitColor.SAFFRON) return content()
    val dark = isSystemInDarkTheme()
    val base = MaterialTheme.colorScheme
    val primary = if (dark) color.dark else color.light
    MaterialTheme(
        colorScheme = base.copy(
            primary = primary,
            onPrimary = if (dark) base.background else Color.White,
            primaryContainer = lerp(base.background, primary, if (dark) 0.35f else 0.22f),
            onPrimaryContainer = base.onSurface,
            secondaryContainer = lerp(base.background, primary, if (dark) 0.35f else 0.22f),
            onSecondaryContainer = base.onSurface,
        ),
        content = content,
    )
}
