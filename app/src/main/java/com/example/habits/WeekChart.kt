package com.example.habits

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.TextStyle
import kotlinx.coroutines.delay

/** How well a day went, in steps with colours that are easy to tell apart. */
enum class DayLevel(val light: Color, val dark: Color) {
    /** Less than a quarter, also nothing. */
    LOW(Color(0xFFC4352B), Color(0xFFFF7A6E)),

    /** Less than half. */
    SOME(Color(0xFFC75B00), Color(0xFFFFA04D)),

    /** Less than three quarters. */
    HALF(Color(0xFF947600), Color(0xFFF5D547)),
    MOST(Color(0xFF568A00), Color(0xFFB2DB5A)),

    /** Everything that was due. */
    ALL(Color(0xFF00734C), Color(0xFF2FC98A)),
}

fun dayLevel(share: Share): DayLevel = when {
    share.done >= share.due -> DayLevel.ALL
    share.fraction < 0.25 -> DayLevel.LOW
    share.fraction < 0.5 -> DayLevel.SOME
    share.fraction < 0.75 -> DayLevel.HALF
    else -> DayLevel.MOST
}

/**
 * One column per day, oldest first, filled as far as the day went. The number, the height and the colour all say
 * the same, so that no one has to rely on the colour. Hollow = nothing scheduled, a tick = everything done.
 */
@Composable
fun WeekChart(
    days: List<DatedShare>,
    modifier: Modifier = Modifier,
    selected: LocalDate = days.last().date,
    onSelect: ((LocalDate) -> Unit)? = null,
    /** The selected column bounces once whenever this grows. */
    bounces: Int = 0,
) {
    Row(modifier.widthIn(max = 420.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (day in days) {
            val isSelected = day.date == selected
            val description = describeDay(day.date, day.share)
            val button = if (onSelect == null) Modifier else Modifier
                .clip(RoundedCornerShape(10.dp))
                .selectable(isSelected, role = Role.Button) { onSelect(day.date) }
            DayColumn(
                day,
                isSelected,
                Modifier.weight(1f).then(if (isSelected) Modifier.bounce(bounces) else Modifier).then(button).clearAndSetSemantics {
                    contentDescription = description
                    if (onSelect != null) {
                        this.selected = isSelected
                        role = Role.Button
                        onClick { onSelect(day.date); true }
                    }
                },
            )
        }
    }
}

@Composable
private fun Modifier.bounce(bounces: Int): Modifier {
    val rise = remember { Animatable(0f) }
    // Not again when the chart comes back on screen.
    val seen = remember { intArrayOf(bounces) }
    LaunchedEffect(bounces) {
        if (bounces == seen[0]) return@LaunchedEffect
        seen[0] = bounces
        // Once the colour has reached the end of the row.
        delay(250)
        rise.animateTo(0f, keyframes { durationMillis = 520; 10f at 130; 0f at 260; 4f at 390 })
    }
    return graphicsLayer { translationY = -rise.value.dp.toPx() }
}

@Composable
private fun DayColumn(day: DatedShare, selected: Boolean, modifier: Modifier) {
    val (date, share) = day
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val locale = LocalConfiguration.current.locales[0]
    val level = dayLevel(share)
    val shape = RoundedCornerShape(10.dp)
    val countStyle = MaterialTheme.typography.labelMedium
    // Even an empty day keeps a bit of colour, so that it does not look like one without habits.
    val height by animateFloatAsState(if (share.due == 0) 0f else share.fraction.toFloat().coerceIn(0.08f, 1f), label = "day")

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (share.due == 0) "–" else stringResource(R.string.share_short, share.done, share.due),
            color = if (share.due == 0) colors.onSurfaceVariant else colors.onSurface,
            style = countStyle,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = countStyle.fontSize),
        )
        Box(
            Modifier
                .padding(vertical = 6.dp)
                .fillMaxWidth()
                .height(72.dp)
                .clip(shape)
                .then(if (share.due == 0) Modifier.border(1.dp, colors.outlineVariant, shape) else Modifier.background(colors.outlineVariant)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (share.due > 0) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(height).background(if (dark) level.dark else level.light))
                if (level == DayLevel.ALL) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.Center).size(24.dp),
                        tint = if (dark) colors.background else Color.White,
                    )
                }
            }
        }
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        Box(
            Modifier
                .padding(top = 2.dp)
                .fillMaxWidth()
                .background(if (selected) colors.onSurface else Color.Transparent, CircleShape)
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                amountText(LocalAppSettings.current.calendar.dayOfMonth(date).toDouble()),
                color = if (selected) colors.surface else colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}
