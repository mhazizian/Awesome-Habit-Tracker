package com.example.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate

/** All habits together. Archived habits count for the days they were active, but are not listed. */
@Composable
fun StatisticsScreen(
    histories: List<HabitHistory>,
    today: LocalDate,
    period: Period,
    onPeriod: (Period) -> Unit,
    onBack: () -> Unit,
    onOpen: (habitId: Long) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val lastDays = remember(histories, today) { sevenDays(histories, today) }
    val statistics = rememberStatistics(histories, period, today)

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "top") { IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.statistics),
                modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            ) }
            item(key = "week") { Column(
                Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle(stringResource(R.string.last_7_days))
                WeekSquares(lastDays, showCounts = true)
            } }
            item(key = "period") {
                HorizontalDivider()
                PeriodSwitch(period, onPeriod, Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp))
            }
            if (statistics == null) return@LazyColumn
            statisticsSections(statistics, today, onOpenDay = onOpenDay)
            item(key = "changes") {
                ChangesSection(statistics)
                HorizontalDivider()
            }
            if (statistics.byCategory.isNotEmpty()) item(key = "categories") {
                CategorySection(statistics)
                HorizontalDivider()
            }
            val toAvoid = histories.filter { it.avoid && !it.habit.archived }
            if (toAvoid.isNotEmpty()) item(key = "avoid") {
                AvoidSection(toAvoid, period, today, onOpen)
                HorizontalDivider()
            }
            item(key = "habits") { Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp)) {
                SectionTitle(stringResource(R.string.by_habit))
                Text(
                    stringResource(R.string.by_habit_help),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } }
            items(statistics.byHabit, key = { it.habit.id }) { (habit, trend, color) ->
                HabitColorTheme(color) {
                    HabitShare(habit.name, trend, compare = statistics.period != Period.ALL, onOpen = { onOpen(habit.id) })
                }
            }
        }
    }
}

@Composable
private fun HabitShare(name: String, trend: Trend, compare: Boolean, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val percent = trend.recent.reliablePercent
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.open_details), onClick = onOpen)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (percent == null) "–" else stringResource(R.string.percent, percent),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Box(Modifier.fillMaxWidth().height(8.dp).background(colors.outlineVariant, CircleShape)) {
            if (percent != null && percent > 0) {
                Box(Modifier.fillMaxWidth(percent / 100f).fillMaxHeight().background(colors.primary, CircleShape))
            }
        }
        val note = when {
            trend.recent.due == 0 -> stringResource(R.string.nothing_to_count)
            percent == null -> shareText(trend.recent)
            compare -> changeText(trend.change)
            else -> null
        }
        if (note != null) Text(note, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
        )
    }
}
