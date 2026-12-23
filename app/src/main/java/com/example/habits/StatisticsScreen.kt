package com.example.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
    onBack: () -> Unit,
    onOpen: (habitId: Long) -> Unit,
) {
    val lastDays = remember(histories, today) { lastSevenDays(histories, today) }
    val byHabit = remember(histories, today) {
        histories.filterNot { it.habit.archived }
            .map { it.habit to trend(listOf(it), today) }
            .sortedByDescending { (_, trend) -> trend.recent.percent ?: -1 }
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.statistics),
                modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle(stringResource(R.string.last_7_days))
                WeekSquares(lastDays, showCounts = true)
            }
            HorizontalDivider()
            TrendSection(histories, today)
            HorizontalDivider()
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp)) {
                SectionTitle(stringResource(R.string.by_habit))
                Text(
                    stringResource(R.string.by_habit_help),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            byHabit.forEach { (habit, trend) -> HabitShare(habit.name, trend, onOpen = { onOpen(habit.id) }) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun HabitShare(name: String, trend: Trend, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val percent = trend.recent.percent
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
        Text(changeText(trend), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
            onBack = {},
            onOpen = {},
        )
    }
}
