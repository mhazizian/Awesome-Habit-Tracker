package com.example.habits

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle

/** The darker (or, in dark mode, brighter), the more was done. Grey = nothing done. */
fun shareColor(share: Share, colors: ColorScheme): Color {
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

/** For something to avoid: days without are pale, so that those on which it happened stand out. Within the limit it is no slip. */
fun avoidColor(share: Share, colors: ColorScheme): Color = when {
    share.done < share.due -> colors.error
    share.fraction < 1 && share.due > 0 -> lerp(colors.primaryContainer, colors.primary, 0.7f)
    else -> colors.primaryContainer
}

/** Such as "Wednesday, 23 December 2026: 2 of 4 done". */
@Composable
fun describeDay(date: LocalDate, share: Share): String {
    val fullDate = rememberFormatter(FULL_DATE).format(date)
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
 * @param height from 0 to 1, or null for nothing
 * @param alarm in red, for something to avoid
 */
class Bar(val height: Float?, val description: String, val alarm: Boolean = false)

/**
 * Tapping a place shows its numbers above the chart, and screen readers find every place with its numbers.
 *
 * @param line joins the points instead of drawing bars. Places without a value are passed over.
 * @param reference a dashed line to compare with, from 0 to 1
 * @param axis what the top, the middle and the bottom mean
 * @param ends what to write under the first and the last place
 */
@Composable
fun TrendChart(
    bars: List<Bar>,
    line: Boolean,
    ends: Pair<String, String>,
    axis: List<String>,
    modifier: Modifier = Modifier,
    reference: Float? = null,
) {
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable(bars.size) {
        mutableIntStateOf(bars.indexOfLast { it.height != null }.let { if (it < 0) bars.lastIndex else it })
    }
    val axisStyle = MaterialTheme.typography.labelSmall
    // Half a label's height, so that the grid lines meet the middle of their labels.
    val inset = with(LocalDensity.current) { axisStyle.lineHeight.toDp() / 2 }
    val plotHeight = 104.dp + inset * 2

    Column(modifier) {
        Text(bars[selected].description, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .height(plotHeight)
                        .padding(vertical = inset)
                        .drawBehind {
                            for (height in listOf(0f, 0.5f, 1f)) {
                                val y = size.height * height
                                drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                            if (reference != null) {
                                val y = size.height * (1 - reference)
                                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                                drawLine(colors.onSurfaceVariant, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dash)
                            }
                            if (line) drawTrend(bars, selected, colors.primary, colors.background)
                        },
                ) {
                    bars.forEachIndexed { index, bar ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(selected = index == selected, interactionSource = null, indication = null) { selected = index }
                                .semantics { contentDescription = bar.description },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (bar.height != null && !line) {
                                val width = Modifier.fillMaxWidth(0.7f).widthIn(max = 18.dp)
                                val color = if (bar.alarm) colors.error else colors.primary
                                Box(
                                    (if (bar.height == 0f) width.height(2.dp) else width.fillMaxHeight(bar.height)).background(
                                        if (index == selected) color else lerp(colors.background, color, 0.6f),
                                        RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                                    ),
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(ends.first, color = colors.onSurfaceVariant, style = axisStyle)
                    Text(ends.second, color = colors.onSurfaceVariant, style = axisStyle, textAlign = TextAlign.End)
                }
            }
            Column(Modifier.height(plotHeight), verticalArrangement = Arrangement.SpaceBetween) {
                for (label in axis) Text(label, color = colors.onSurfaceVariant, style = axisStyle)
            }
        }
    }
}

private fun DrawScope.drawTrend(bars: List<Bar>, selected: Int, color: Color, background: Color) {
    val step = size.width / bars.size
    fun at(index: Int, height: Float): Offset {
        val x = step * (index + 0.5f)
        return Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x else x, size.height * (1 - height))
    }
    val points = bars.mapIndexedNotNull { index, bar -> bar.height?.let { at(index, it) } }
    if (points.size > 1) {
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(path)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(area, color.copy(alpha = 0.1f))
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
    val chosen = bars.getOrNull(selected)?.height?.let { at(selected, it) } ?: return
    drawCircle(background, 7.dp.toPx(), chosen)
    drawCircle(color, 5.dp.toPx(), chosen)
}

/** The shape of a trend beside a name, without numbers. Heights are from 0 to 1. */
@Composable
fun Sparkline(heights: List<Float?>, line: Boolean, color: Color, modifier: Modifier = Modifier) {
    val rest = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(64.dp, 24.dp)) {
        val step = size.width / heights.size
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun x(place: Float) = if (rtl) size.width - place else place
        if (line) {
            val points = heights.mapIndexedNotNull { index, height ->
                height?.let { Offset(x(step * (index + 0.5f)), 2.dp.toPx() + (size.height - 4.dp.toPx()) * (1 - it)) }
            }
            for ((a, b) in points.zipWithNext()) drawLine(color, a, b, 2.dp.toPx(), StrokeCap.Round)
        } else {
            heights.forEachIndexed { index, height ->
                val tall = maxOf(size.height * (height ?: 0f), 1.dp.toPx())
                val width = step * 0.7f
                val start = step * index + step * 0.15f
                drawRect(
                    if (height == null || height == 0f) rest else color,
                    Offset(if (rtl) size.width - start - width else start, size.height - tall),
                    Size(width, tall),
                )
            }
        }
    }
}

/** A name, a value and how far it got. */
@Composable
fun Meter(name: String, value: String, fraction: Float, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium)
            Text(value, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).background(colors.outlineVariant, CircleShape)) {
            if (fraction > 0) Box(Modifier.fillMaxWidth(fraction.coerceAtMost(1f)).fillMaxHeight().background(colors.primary, CircleShape))
        }
    }
}

/** What a weekday adds up to. The [strong] one stands out. */
class WeekdayBar(val fraction: Float?, val text: String, val strong: Boolean)

/**
 * One square per day, with weeks as columns, like GitHub. The squares use the colours of [shareColor].
 * Tapping one selects its day; screen readers move through the days with actions.
 *
 * @param weekdays drawn at the end of the rows, from the first day of the week
 */
@Composable
fun DayGrid(
    days: List<DatedShare>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    describe: @Composable (DatedShare) -> String,
    weekdays: List<WeekdayBar>,
    barColor: Color,
    modifier: Modifier = Modifier,
    color: (Share, ColorScheme) -> Color = ::shareColor,
) {
    val colors = MaterialTheme.colorScheme
    val calendar = LocalAppSettings.current.calendar
    val monthName = rememberFormatter("LLL")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val firstDay = firstDayOfWeek()
    val first = days.first().date
    val columns = gridCell(days.last().date, first, firstDay).column + 1
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val labelHeight = with(LocalDensity.current) { labelStyle.lineHeight.toDp() } + 4.dp
    val description = describe(days.first { it.date == selected })
    val previous = stringResource(R.string.previous_day)
    val next = stringResource(R.string.next_day)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val names = weekFrom(firstDay).map { it.getDisplayName(TextStyle.NARROW_STANDALONE, LocalConfiguration.current.locales[0]) }
        val nameWidth = with(density) { names.maxOf { measurer.measure(it, labelStyle).size.width }.toDp() }
        val textWidth = with(density) { weekdays.maxOf { measurer.measure(it.text, labelStyle.copy(fontWeight = FontWeight.Bold)).size.width }.toDp() }
        // 36 dp for the bars, and 6 dp between the parts.
        val sideWidth = 10.dp + nameWidth + 6.dp + 36.dp + 6.dp + textWidth + 1.dp
        // Large text needs higher rows.
        val lowest = maxOf(16.dp, with(density) { labelStyle.lineHeight.toDp() })
        val cell = ((maxWidth - sideWidth) / columns).coerceIn(lowest, maxOf(24.dp, lowest))
        // Opens at the newest days.
        val scroll = rememberSaveable(columns, saver = ScrollState.Saver) { ScrollState(Int.MAX_VALUE) }
        Row { Canvas(
            Modifier
                .weight(1f, fill = false)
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
                val dayOfMonth = calendar.dayOfMonth(day.date)
                if (dayOfMonth == 1 || day.date == first && dayOfMonth <= 14) {
                    val name = monthName.format(day.date)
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
                    drawRoundRect(color(day.share, colors), topLeft, square, corner)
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
            Column(Modifier.padding(start = 10.dp, top = labelHeight)) {
                weekdays.forEachIndexed { index, bar ->
                    val fullName = weekFrom(firstDay)[index].getDisplayName(TextStyle.FULL_STANDALONE, LocalConfiguration.current.locales[0])
                    val label = stringResource(R.string.labelled, fullName, bar.text)
                    Row(
                        Modifier.height(cell).clearAndSetSemantics { contentDescription = label },
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(names[index], Modifier.width(nameWidth), style = labelStyle, maxLines = 1)
                        Box(Modifier.width(36.dp)) {
                            if (bar.fraction != null) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(bar.fraction.coerceIn(0.03f, 1f))
                                        .height(10.dp)
                                        .background(if (bar.strong) barColor else lerp(colors.background, barColor, 0.45f), RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                        Text(
                            bar.text,
                            Modifier.width(textWidth + 1.dp),
                            style = if (bar.strong) labelStyle.copy(color = colors.onSurface, fontWeight = FontWeight.Bold) else labelStyle,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
