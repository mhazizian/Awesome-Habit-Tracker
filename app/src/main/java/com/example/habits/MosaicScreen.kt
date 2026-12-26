package com.example.habits

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.launch

/** The star of the day on the Today screen, which opens the mosaic. */
@Composable
fun MosaicStrip(state: DayState, turns: Int, onOpen: () -> Unit) {
    val left = state.star.count { it.fraction < 1 }
    HorizontalDivider()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = 24.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Another day has another star, instead of this one changing into it.
        key(state.date) { GrowingStar(state.star, turns, Modifier.size(64.dp)) }
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    state.star.isEmpty() -> stringResource(R.string.star_none)
                    left == 0 -> stringResource(R.string.star_whole)
                    else -> pluralStringResource(R.plurals.star_left, left, left)
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Help(stringResource(R.string.labelled, rememberFormatter("LLLL").format(state.date), wholeStars(state.wholeDays)))
        }
        Icon(painterResource(R.drawable.ic_next), stringResource(R.string.open_mosaic), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(Modifier.padding(bottom = 14.dp))
}

@Composable
private fun wholeStars(count: Int) = pluralStringResource(R.plurals.whole_stars, count, count)

/** A star per day, a picture per month. Tapping an older month shows it at the top. */
@Composable
fun MosaicScreen(
    histories: List<HabitHistory>,
    today: LocalDate,
    categories: Map<String, HabitColor>,
    category: String?,
    onCategory: (String?) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onBack: () -> Unit,
) {
    val calendar = LocalAppSettings.current.calendar
    val months = rememberInBackground(histories, today, calendar) { mosaicMonths(histories, today, calendar) }
    /** Also says which month is shown. */
    var selected by rememberSaveable { mutableStateOf(today) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding), listState, contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "top") {
                IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                }
                Text(
                    stringResource(R.string.mosaic),
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (categories.isNotEmpty()) CategoryFilter(categories, category, onCategory)
                HorizontalDivider()
            }
            if (months == null) return@LazyColumn
            val shown = months.find { it.start == calendar.monthStart(selected) } ?: months.first()
            val day = shown.days.find { it.date == selected } ?: shown.days.last()
            item(key = "month") {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 14.dp)) {
                    SectionTitle(rememberFormatter("LLLLyyyy").format(shown.start))
                    Text(wholeStars(shown.whole), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    MonthPanel(shown, day.date, onSelect = { selected = it }, Modifier.padding(vertical = 12.dp))
                    Text(describeDay(day.date, day.share), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { onOpenDay(day.date) }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.open_day)) }
                    Help(stringResource(R.string.mosaic_help) + if (shown.hasFrame) " " + stringResource(R.string.mosaic_help_frame) else "")
                }
            }
            val others = months.filter { it != shown }
            if (others.isEmpty()) return@LazyColumn
            item(key = "others") {
                HorizontalDivider()
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp)) { SectionTitle(stringResource(R.string.other_months)) }
            }
            items(others.chunked(3), key = { it.first().start.toEpochDay() }) { row ->
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.Top) {
                    for (month in row) {
                        SmallMonth(month, Modifier.weight(1f)) {
                            selected = month.days.last().date
                            scope.launch { listState.animateScrollToItem(0) }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val MosaicDay.share get() = Share(pieces.count { it.fraction >= 1 }, pieces.size)

/** The width of the frame and the space inside it, as a part of the whole width. */
private const val FRAME = 0.016f
private const val EDGE = 0.045f

@Composable
private fun MonthPanel(month: MosaicMonth, selected: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier) {
    val calendar = LocalAppSettings.current.calendar
    val weeks = monthWeeks(month.start, firstDayOfWeek(), calendar)
    val days = month.days.associateBy { it.date }
    val outline = MaterialTheme.colorScheme.onSurface
    Box(modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(panelRatio(weeks.size, month.hasFrame))) {
        MonthPicture(month, weeks, Modifier.fillMaxSize(), ahead = true)
        // Only the space inside the frame, whose size depends on the width.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val edge = if (month.hasFrame) maxWidth * EDGE else 0.dp
            Column(Modifier.padding(edge)) {
                for (week in weeks) Row(Modifier.weight(1f)) {
                    for (date in week) {
                        val day = days[date]
                        val cell = Modifier.weight(1f).aspectRatio(1f)
                        if (day == null) {
                            Spacer(cell)
                            continue
                        }
                        val description = describeDay(day.date, day.share)
                        Spacer(
                            cell
                                .selectable(day.date == selected, role = Role.Button) { onSelect(day.date) }
                                .semantics { contentDescription = description },
                        )
                    }
                }
            }
            // On top, because a neighbour would cover a part of it.
            val row = weeks.indexOfFirst { selected in it }
            if (row >= 0) {
                val side = (maxWidth - edge * 2) / 7
                Box(
                    Modifier
                        .padding(start = edge + side * weeks[row].indexOf(selected), top = edge + side * row)
                        .size(side)
                        .border(2.dp, outline, RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
private fun SmallMonth(month: MosaicMonth, modifier: Modifier, onShow: () -> Unit) {
    val weeks = monthWeeks(month.start, firstDayOfWeek(), LocalAppSettings.current.calendar)
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onShow).heightIn(min = 48.dp).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MonthPicture(month, weeks, Modifier.fillMaxWidth().aspectRatio(panelRatio(weeks.size, month.hasFrame)))
        Text(
            rememberFormatter("LLLLyyyy").format(month.start),
            Modifier.padding(top = 4.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            wholeStars(month.whole),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Width to height, so that every day is a square. */
private fun panelRatio(weeks: Int, framed: Boolean): Float {
    val edge = if (framed) EDGE else 0f
    return 1 / ((1 - 2 * edge) / 7 * weeks + 2 * edge)
}

/**
 * The frame and all stars of a month. They have hundreds of small shapes, which are far too slow to draw again in every
 * frame while the page scrolls, so they are drawn once, in the background, into a picture.
 *
 * @param ahead whether days still to come get a dot
 */
@Composable
private fun MonthPicture(month: MosaicMonth, weeks: List<List<LocalDate?>>, modifier: Modifier, ahead: Boolean = false) {
    val colors = starColors()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val picture = rememberInBackground(month, weeks, colors, density, direction, size) {
        val image = ImageBitmap(maxOf(size.width, 1), maxOf(size.height, 1))
        CanvasDrawScope().draw(density, direction, Canvas(image), size.toSize()) { drawMonth(month, weeks, colors, ahead) }
        image
    }
    Canvas(modifier.onSizeChanged { size = it }) { picture?.let { drawImage(it) } }
}

private fun DrawScope.drawMonth(month: MosaicMonth, weeks: List<List<LocalDate?>>, colors: StarColors, ahead: Boolean) {
    frame(month, weeks, colors)
    val days = month.days.associateBy { it.date }
    val last = month.days.last().date
    val edge = if (month.hasFrame) size.width * EDGE else 0f
    val side = (size.width - 2 * edge) / 7
    weeks.forEachIndexed { row, week ->
        week.forEachIndexed { column, date ->
            val at = Offset(edge + (if (layoutDirection == LayoutDirection.Rtl) 6 - column else column) * side, edge + row * side)
            val day = days[date]
            if (day != null) drawStar(day.pieces, colors, at, side)
            else if (ahead && date != null && date > last) drawFutureStar(colors, at, side)
        }
    }
}

private fun DrawScope.frame(month: MosaicMonth, weeks: List<List<LocalDate?>>, colors: StarColors) {
    if (!month.hasFrame) return
    val kept = month.days.filter { it.kept == true }.map { it.date }.toSet()
    val dates = weeks.flatten().filterNotNull()
    drawFrame(dates.size, { dates[it] in kept }, colors, size.width * FRAME)
}

@PreviewLightDark
@Composable
private fun MosaicScreenPreview() {
    val today = LocalDate.of(2026, 12, 26)
    val colors = listOf(HabitColor.GREEN, HabitColor.GREEN, HabitColor.BLUE, HabitColor.INDIGO, HabitColor.INDIGO, HabitColor.SAFFRON, HabitColor.PURPLE)
    // Each habit begins later than the one before, so that the stars have different numbers of pieces.
    val histories = colors.mapIndexed { index, color ->
        val age = 85L - index * 11
        HabitHistory(
            Habit(index + 1L, "Habit $index", DayOfWeek.entries.toSet(), today.minusDays(age)),
            done = (0..age).filter { (it * 7 + index * 5) % 13 > 1 && it % 9 != 4L }.map(today::minusDays).toSet(),
            pastSchedules = emptyList(),
            color = color,
        )
    } + HabitHistory(
        Habit(20, "Sweets", DayOfWeek.entries.toSet(), today.minusDays(85), type = HabitType.AVOID), emptySet(), emptyList(),
        amounts = listOf(3L, 10L, 40L).associate { today.minusDays(it) to DayEntry.Amount(1.0) },
    )
    HabitsTheme { MosaicScreen(histories, today, mapOf("Health" to HabitColor.GREEN, "Mind" to HabitColor.INDIGO), null, {}, {}, {}) }
}
