package com.example.habits

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import kotlin.math.abs

/** Seven squares, oldest first: the darker (or, in dark mode, brighter), the more was done. Hollow = nothing scheduled. */
@Composable
fun WeekSquares(
    days: List<DatedShare>,
    modifier: Modifier = Modifier,
    showCounts: Boolean = false,
    selected: LocalDate = days.last().date,
    onSelect: ((LocalDate) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val shape = RoundedCornerShape(8.dp)
    Row(modifier.widthIn(max = 420.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { (date, share) ->
            val isSelected = date == selected
            val description = describeDay(date, share)
            val button = if (onSelect == null) Modifier else Modifier
                .clip(shape)
                .selectable(isSelected, role = Role.Button) { onSelect(date) }
                .clearAndSetSemantics {
                    contentDescription = description
                    this.selected = isSelected
                    role = Role.Button
                    onClick { onSelect(date); true }
                }
            Column(Modifier.weight(1f).then(button), horizontalAlignment = Alignment.CenterHorizontally) {
                val fraction = if (share.due == 0) 0f else share.done.toFloat() / share.due
                val fill = when {
                    share.due == 0 -> colors.background
                    share.done == 0 -> colors.outlineVariant
                    fraction <= 1 / 3f -> lerp(colors.primaryContainer, colors.primary, 0.2f)
                    fraction <= 2 / 3f -> lerp(colors.primaryContainer, colors.primary, 0.45f)
                    fraction < 1f -> lerp(colors.primaryContainer, colors.primary, 0.7f)
                    else -> colors.primary
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(fill, shape)
                        .then(
                            when {
                                isSelected && onSelect != null -> Modifier.border(2.dp, colors.onSurface, shape)
                                share.due == 0 -> Modifier.border(1.dp, colors.outlineVariant, shape)
                                else -> Modifier
                            },
                        ),
                )
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    modifier = Modifier.padding(top = 4.dp),
                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                    style = if (isSelected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                )
                if (showCounts) {
                    Text(
                        if (share.due == 0) "–" else stringResource(R.string.share_short, share.done, share.due),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

/** Such as "Wednesday, 23 December 2026: 2 of 4 done". */
@Composable
fun describeDay(date: LocalDate, share: Share): String {
    val locale = LocalConfiguration.current.locales[0]
    val fullDate = remember(date, locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(date)
    }
    return if (share.due == 0) stringResource(R.string.day_nothing, fullDate)
    else stringResource(R.string.day_share, fullDate, share.done, share.due)
}

/** The 28-day summary and a weekly bar chart, for one habit or for several together. */
@Composable
fun TrendSection(histories: List<HabitHistory>, today: LocalDate) {
    val firstDay = firstDayOfWeek(LocalConfiguration.current.locales[0])
    val trend = remember(histories, today) { trend(histories, today) }
    val weeks = remember(histories, today, firstDay) { weeklyShares(histories, today, firstDay) }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 18.dp)) {
        Text(
            stringResource(R.string.trend),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            trend.recent.percent?.let { stringResource(R.string.last_28_days, it) }
                ?: stringResource(R.string.last_28_days_none),
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            changeText(trend),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        WeeklyChart(weeks, Modifier.padding(top = 18.dp))
    }
}

@Composable
fun changeText(trend: Trend): String {
    val change = trend.change ?: return stringResource(R.string.change_unknown)
    return when {
        change > 0 -> pluralStringResource(R.plurals.change_up, change, change)
        change < 0 -> pluralStringResource(R.plurals.change_down, abs(change), abs(change))
        else -> stringResource(R.string.change_none)
    }
}

/** Tapping a bar shows its numbers above the chart. A week with nothing due has no bar; 0% has a thin line. */
@Composable
private fun WeeklyChart(weeks: List<DatedShare>, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    }
    var selected by rememberSaveable { mutableIntStateOf(weeks.lastIndex) }
    val axisStyle = MaterialTheme.typography.labelSmall
    // Half a label's height, so that the grid lines meet the middle of their labels.
    val inset = with(LocalDensity.current) { axisStyle.lineHeight.toDp() / 2 }
    val plotHeight = 120.dp + inset * 2

    @Composable
    fun describe(week: DatedShare): String {
        val start = formatter.format(week.date)
        val percent = week.share.percent ?: return stringResource(R.string.week_nothing, start)
        return stringResource(R.string.week_share, start, week.share.done, week.share.due, percent)
    }

    Column(modifier) {
        Text(describe(weeks[selected]), style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.height(plotHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                for (percent in listOf(100, 50, 0)) {
                    Text(stringResource(R.string.percent, percent), color = colors.onSurfaceVariant, style = axisStyle)
                }
            }
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .height(plotHeight)
                        .padding(vertical = inset)
                        .drawBehind {
                            for (line in listOf(0f, 0.5f, 1f)) {
                                val y = size.height * line
                                drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                        },
                ) {
                    weeks.forEachIndexed { index, week ->
                        val description = describe(week)
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(selected = index == selected) { selected = index }
                                .semantics { contentDescription = description },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (week.share.due > 0) {
                                val bar = Modifier.fillMaxWidth(0.6f).widthIn(max = 24.dp)
                                Box(
                                    (if (week.share.done == 0) bar.height(2.dp)
                                    else bar.fillMaxHeight(week.share.done.toFloat() / week.share.due))
                                        .background(
                                            if (index == selected) colors.primary
                                            else lerp(colors.primaryContainer, colors.primary, 0.6f),
                                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatter.format(weeks.first().date), color = colors.onSurfaceVariant, style = axisStyle)
                    Text(
                        stringResource(R.string.this_week),
                        color = colors.onSurfaceVariant,
                        style = axisStyle,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}
