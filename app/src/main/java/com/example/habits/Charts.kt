package com.example.habits

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** The darker (or, in dark mode, brighter), the more was done. Grey = nothing done. */
private fun shareColor(share: Share, colors: ColorScheme): Color {
    val fraction = share.fraction
    return when {
        share.due == 0 -> colors.background
        fraction == 0.0 -> colors.outlineVariant
        fraction <= 1 / 3.0 -> lerp(colors.primaryContainer, colors.primary, 0.2f)
        fraction <= 2 / 3.0 -> lerp(colors.primaryContainer, colors.primary, 0.45f)
        share.done < share.due -> lerp(colors.primaryContainer, colors.primary, 0.7f)
        else -> colors.primary
    }
}

/** Seven squares, oldest first, in the colours of [shareColor]. Hollow = nothing scheduled. */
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
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(shareColor(share, colors), shape)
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

/** The numbers behind a share, with a percentage only when enough days support it. */
@Composable
fun shareText(share: Share): String {
    val percent = share.reliablePercent
    return when {
        share.due == 0 -> stringResource(R.string.share_nothing)
        percent == null -> stringResource(R.string.share_few_days, share.done, share.due)
        share.hasParts -> stringResource(R.string.share_parts, share.done, share.due, percent)
        else -> stringResource(R.string.share_percent, share.done, share.due, percent)
    }
}

/**
 * @param height from 0 to 1, or null for no bar
 * @param pale when few days are behind it
 * @param label drawn under the bar, when the bars are few enough
 */
class Bar(val height: Float?, val description: String, val label: String? = null, val pale: Boolean = false) {
    constructor(share: Share, description: String, label: String? = null) : this(
        height = if (share.due == 0) null else share.fraction.toFloat(),
        description = description,
        label = label,
        pale = share.due > 0 && share.reliablePercent == null,
    )
}

/**
 * Tapping a bar shows its numbers above the chart. A bar with nothing due is left out, and zero is a thin line.
 *
 * @param axis what the top, the middle and the bottom mean; percentages when it is null
 * @param ends what to write under the first and last bar, for bars without labels of their own
 */
@Composable
fun BarChart(
    bars: List<Bar>,
    modifier: Modifier = Modifier,
    initial: Int = bars.lastIndex,
    ends: Pair<String, String>? = null,
    axis: List<String>? = null,
) {
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable(bars.size) { mutableIntStateOf(initial) }
    val axisStyle = MaterialTheme.typography.labelSmall
    // Half a label's height, so that the grid lines meet the middle of their labels.
    val inset = with(LocalDensity.current) { axisStyle.lineHeight.toDp() / 2 }
    val plotHeight = 120.dp + inset * 2

    Column(modifier) {
        Text(bars[selected].description, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.height(plotHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                for (label in axis ?: listOf(100, 50, 0).map { stringResource(R.string.percent, it) }) {
                    Text(label, color = colors.onSurfaceVariant, style = axisStyle)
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
                    bars.forEachIndexed { index, bar ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(selected = index == selected) { selected = index }
                                .semantics { contentDescription = bar.description },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (bar.height != null) {
                                val width = Modifier.fillMaxWidth(0.6f).widthIn(max = 24.dp)
                                val strength = if (bar.pale) 0.15f else 0.6f
                                Box(
                                    (if (bar.height == 0f) width.height(2.dp)
                                    else width.fillMaxHeight(bar.height))
                                        .background(
                                            if (index == selected) colors.primary
                                            else lerp(colors.primaryContainer, colors.primary, strength),
                                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
                if (ends != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ends.first, color = colors.onSurfaceVariant, style = axisStyle)
                        Text(ends.second, color = colors.onSurfaceVariant, style = axisStyle, textAlign = TextAlign.End)
                    }
                } else {
                    // Each bar announces itself, so these are only visual.
                    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                        for (bar in bars) {
                            Text(
                                bar.label.orEmpty(),
                                modifier = Modifier.weight(1f),
                                color = colors.onSurfaceVariant,
                                style = axisStyle,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One square per day, with weeks as columns, like GitHub. The squares use the colours of [WeekSquares].
 * Tapping one selects its day; screen readers move through the days with actions.
 */
@Composable
fun DayGrid(
    days: List<DatedShare>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    describe: @Composable (DatedShare) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val firstDay = firstDayOfWeek(locale)
    val first = days.first().date
    val columns = gridCell(days.last().date, first, firstDay).column + 1
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val labelHeight = with(LocalDensity.current) { labelStyle.lineHeight.toDp() } + 4.dp
    val description = describe(days.first { it.date == selected })
    val previous = stringResource(R.string.previous_day)
    val next = stringResource(R.string.next_day)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cell = (maxWidth / columns).coerceIn(16.dp, 28.dp)
        // Opens at the newest days.
        val scroll = rememberSaveable(columns, saver = ScrollState.Saver) { ScrollState(Int.MAX_VALUE) }
        Canvas(
            Modifier
                .horizontalScroll(scroll)
                .size(cell * columns, labelHeight + cell * 7)
                .pointerInput(days, rtl) {
                    detectTapGestures { tap ->
                        val side = cell.toPx()
                        val x = if (rtl) size.width - tap.x else tap.x
                        val row = ((tap.y - labelHeight.toPx()) / side).toInt()
                        val column = (x / side).toInt()
                        days.find { gridCell(it.date, first, firstDay) == GridCell(column, row) }
                            ?.let { onSelect(it.date) }
                    }
                }
                .semantics {
                    contentDescription = description
                    customActions = listOfNotNull(
                        CustomAccessibilityAction(previous) { onSelect(selected.minusDays(1)); true }
                            .takeIf { selected > first },
                        CustomAccessibilityAction(next) { onSelect(selected.plusDays(1)); true }
                            .takeIf { selected < days.last().date },
                    )
                },
        ) {
            val side = cell.toPx()
            val gap = 2.dp.toPx()
            val square = Size(side - gap, side - gap)
            val corner = CornerRadius(3.dp.toPx())
            var labelledUntil = 0f
            for (day in days) {
                val (column, row) = gridCell(day.date, first, firstDay)
                val start = column * side
                val topLeft = Offset(if (rtl) size.width - start - square.width else start, labelHeight.toPx() + row * side)
                // A first month that is nearly over would leave no room for the name of the next one.
                if (day.date.dayOfMonth == 1 || day.date == first && first.dayOfMonth <= 14) {
                    val name = day.date.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
                    val label = measurer.measure(name, labelStyle)
                    if (start >= labelledUntil && start + label.size.width <= size.width) {
                        drawText(label, topLeft = Offset(if (rtl) size.width - start - label.size.width else start, 0f))
                        labelledUntil = start + label.size.width + side / 2
                    }
                }
                if (day.share.due == 0) {
                    val line = 1.dp.toPx()
                    drawRoundRect(
                        colors.outlineVariant,
                        topLeft + Offset(line / 2, line / 2),
                        Size(square.width - line, square.height - line),
                        corner,
                        Stroke(line),
                    )
                } else {
                    drawRoundRect(shareColor(day.share, colors), topLeft, square, corner)
                }
                if (day.date == selected) {
                    val line = 2.dp.toPx()
                    drawRoundRect(
                        colors.onSurface,
                        topLeft + Offset(line / 2, line / 2),
                        Size(square.width - line, square.height - line),
                        corner,
                        Stroke(line),
                    )
                }
            }
        }
    }
}
