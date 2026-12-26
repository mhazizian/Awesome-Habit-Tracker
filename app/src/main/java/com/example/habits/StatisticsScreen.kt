package com.example.habits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate

/** All habits together, or those of one category. Archived habits count for the days they were active, but are not listed. */
@Composable
fun StatisticsScreen(
    histories: List<HabitHistory>,
    today: LocalDate,
    period: Period,
    onPeriod: (Period) -> Unit,
    onBack: () -> Unit,
    onOpen: (habitId: Long) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenMosaic: () -> Unit,
    categories: Map<String, HabitColor>,
    category: String?,
    onCategory: (String?) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val statistics = rememberStatistics(histories, period, today)
    val toAvoid = histories.filter { it.avoid && !it.habit.archived }

    HabitColorTheme(categories[category] ?: HabitColor.SAFFRON) { Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(innerPadding),
            // While there is only the top, the place in the list would be lost.
            state = if (statistics == null) rememberLazyListState() else listState,
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "top") {
                IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                }
                Text(
                    stringResource(R.string.statistics),
                    modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                PeriodSwitch(period, onPeriod, Modifier.padding(horizontal = 24.dp))
                if (categories.isNotEmpty()) CategoryFilter(categories, category, onCategory)
                HorizontalDivider()
            }
            if (statistics == null) return@LazyColumn
            statisticsSections(PageStatistics(statistics), today, onOpenDay = onOpenDay)
            if (statistics.byHabit.isNotEmpty()) {
                item(key = "habits") {
                    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp)) { SectionTitle(stringResource(R.string.habit_list)) }
                }
                items(statistics.byHabit, key = { it.habit.id }) { habit ->
                    HabitColorTheme(habit.color) { HabitLine(habit, compare = period != Period.ALL, onOpen = { onOpen(habit.habit.id) }) }
                }
            }
            if (toAvoid.isNotEmpty()) {
                item(key = "avoid") {
                    HorizontalDivider(Modifier.padding(top = 10.dp))
                    AvoidHeading(Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 4.dp))
                }
                items(toAvoid, key = { it.habit.id }) { AvoidLine(it, period, today, onOpen = { onOpen(it.habit.id) }) }
            }
            item(key = "mosaic") {
                HorizontalDivider(Modifier.padding(top = 10.dp))
                // The only way to it when it is hidden on the Today screen.
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenMosaic).padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.mosaic), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Icon(painterResource(R.drawable.ic_next), stringResource(R.string.open_mosaic), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } }
}

@Composable
private fun HabitLine(habit: HabitTrend, compare: Boolean, onOpen: () -> Unit) {
    val recent = habit.trend.recent
    val percent = recent.reliablePercent
    val change = habit.trend.change.takeIf { compare }
    val value = if (percent == null) {
        if (recent.due == 0) "–" else stringResource(R.string.share_short, recent.done, recent.due)
    } else {
        stringResource(R.string.percent, percent)
    }
    Line(
        habit.habit.name,
        value,
        change,
        description = listOfNotNull(
            if (recent.due == 0) stringResource(R.string.nothing_to_count) else shareText(recent),
            change?.let { changeText(it) },
        ),
        onOpen,
    ) { Sparkline(habit.points.map { it.share?.fraction?.toFloat() }, line = true, MaterialTheme.colorScheme.primary, it) }
}

@Composable
private fun AvoidLine(history: HabitHistory, period: Period, today: LocalDate, onOpen: () -> Unit) {
    val occurrences = rememberOccurrences(history, period, today) ?: return
    val most = occurrences.points.maxOf { it.count }.coerceAtLeast(1)
    Line(
        history.habit.name,
        stringResource(R.string.times_short, amountText(occurrences.total.toDouble())),
        occurrences.change,
        description = listOfNotNull(timesText(occurrences.total), occurrenceChange(occurrences).takeIf { period != Period.ALL }),
        onOpen,
    ) { Sparkline(occurrences.points.map { it.count.toFloat() / most }, line = false, if (occurrences.slipped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, it) }
}

/** One habit on one line. Large text leaves no room for the small [chart]. */
@Composable
private fun Line(name: String, value: String, change: Int?, description: List<String>, onOpen: () -> Unit, chart: @Composable (Modifier) -> Unit) {
    val scale = LocalDensity.current.fontScale
    val spoken = (listOf(name) + description).joinToString(". ")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.open_details), role = Role.Button, onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick { onOpen(); true }
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name.isolated(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (scale < 1.4f) chart(Modifier)
        Text(value, Modifier.widthIn(min = 48.dp * scale), textAlign = TextAlign.End, maxLines = 1, style = MaterialTheme.typography.bodyLarge)
        Text(
            when {
                change == null -> ""
                change > 0 -> "▲ " + amountText(change.toDouble())
                change < 0 -> "▼ " + amountText(-change.toDouble())
                else -> "="
            },
            Modifier.widthIn(min = 40.dp * scale),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@PreviewLightDark
@Composable
private fun StatisticsScreenPreview() {
    val today = LocalDate.of(2026, 12, 23)
    fun history(id: Long, name: String, missEvery: Int) = HabitHistory(
        Habit(id, name, DayOfWeek.entries.toSet(), today.minusDays(80)),
        done = (0..80).filter { it % missEvery != 0 }.map { today.minusDays(it.toLong()) }.toSet(),
        pastSchedules = emptyList(),
    )
    HabitsTheme {
        StatisticsScreen(
            listOf(history(1, "Read 20 minutes", 5), history(2, "Walk outside", 2)),
            today,
            period = Period.MONTHS_3,
            onPeriod = {},
            onBack = {},
            onOpen = {},
            onOpenDay = {},
            onOpenMosaic = {},
            categories = mapOf("Health" to HabitColor.GREEN),
            category = null,
            onCategory = {},
        )
    }
}
