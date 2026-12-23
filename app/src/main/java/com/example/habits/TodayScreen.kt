package com.example.habits

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    state: TodayState,
    listState: LazyListState,
    onSetDone: (habitId: Long, date: LocalDate, done: Boolean) -> Unit,
    onOpen: (habitId: Long) -> Unit,
    onOpenStatistics: () -> Unit,
    onAdd: () -> Unit,
) {
    var showArchived by rememberSaveable { mutableStateOf(false) }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState, contentPadding = innerPadding) {
            item { Header(state, onAdd) }
            if (!state.isEmpty) item { LastSevenDays(state.lastDays, onOpenStatistics) }
            if (state.isEmpty) {
                item {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.today_empty),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.scheduled, key = { it.id }) { habit ->
                HabitListRow(
                    habit,
                    onOpen = { onOpen(habit.id) },
                    onSetDone = { onSetDone(habit.id, state.date, it) },
                )
            }
            if (state.notScheduled.isNotEmpty()) {
                item {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.not_scheduled_today),
                        modifier = Modifier
                            .padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)
                            .semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                items(state.notScheduled, key = { it.id }) { habit ->
                    HabitListRow(habit, onOpen = { onOpen(habit.id) }, onSetDone = null)
                }
            }
            if (state.archived.isNotEmpty()) {
                item {
                    HorizontalDivider()
                    TextButton(
                        onClick = { showArchived = !showArchived },
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                    ) {
                        val label = if (showArchived) R.string.hide_archived else R.string.show_archived
                        Text(stringResource(label, state.archived.size))
                    }
                }
                if (showArchived) {
                    items(state.archived, key = { it.id }) { habit ->
                        HabitListRow(habit, onOpen = { onOpen(habit.id) }, onSetDone = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(state: TodayState, onAdd: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
    }
    val progress = when {
        state.scheduled.isEmpty() -> stringResource(R.string.today_nothing_scheduled)
        state.doneCount == state.scheduled.size -> stringResource(R.string.today_all_done)
        else -> stringResource(R.string.today_progress, state.doneCount, state.scheduled.size)
    }
    val date = formatter.format(state.date)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.today_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                if (state.isEmpty) date else stringResource(R.string.today_subtitle, date, progress),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        FilledIconButton(
            onClick = onAdd,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.add_habit))
        }
    }
}

/** Read by screen readers as one button with a short summary. */
@Composable
private fun LastSevenDays(days: List<DatedShare>, onOpenStatistics: () -> Unit) {
    val summary = stringResource(R.string.last_7_days_summary, days.sumOf { it.share.done }, days.sumOf { it.share.due })
    val openLabel = stringResource(R.string.open_statistics)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenStatistics)
            .clearAndSetSemantics {
                contentDescription = summary
                role = Role.Button
                onClick(openLabel) { onOpenStatistics(); true }
            }
            .padding(start = 24.dp, end = 16.dp, top = 4.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.last_7_days),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
            )
            Icon(
                painterResource(R.drawable.ic_next),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WeekSquares(days, Modifier.padding(end = 8.dp))
    }
}

/** Without [onSetDone] the row has no check button. */
@Composable
private fun HabitListRow(habit: HabitRow, onOpen: () -> Unit, onSetDone: ((Boolean) -> Unit)?) {
    HorizontalDivider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.open_details), onClick = onOpen)
                .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(habit.name, style = MaterialTheme.typography.bodyLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                WeekDots(habit.week)
                Text(
                    if (habit.streak == 0) {
                        stringResource(R.string.streak_none)
                    } else {
                        pluralStringResource(R.plurals.streak_days, habit.streak, habit.streak)
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (onSetDone != null) CheckButton(habit.name, habit.doneToday, onSetDone)
    }
}

@Composable
private fun WeekDots(week: List<DayMark>) {
    // Today is left out of the summary: the check button already announces it.
    val past = week.dropLast(1)
    val summary = stringResource(
        R.string.week_summary,
        past.count { it == DayMark.DONE },
        past.count { it == DayMark.OPEN },
    )
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        past.forEach { Dot(it) }
        Box(
            Modifier
                .size(17.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Dot(week.last())
        }
    }
}

@Composable
private fun Dot(mark: DayMark) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.size(10.dp), contentAlignment = Alignment.Center) {
        when (mark) {
            DayMark.DONE -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary, CircleShape))
            DayMark.OPEN -> Box(Modifier.fillMaxSize().border(1.5.dp, muted, CircleShape))
            DayMark.NOT_SCHEDULED -> Box(Modifier.size(10.dp, 2.dp).background(muted.copy(alpha = 0.55f), CircleShape))
        }
    }
}

@Composable
private fun CheckButton(name: String, done: Boolean, onSetDone: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (done) colors.primary else colors.primary.copy(alpha = 0f), label = "fill")
    val outline by animateColorAsState(if (done) colors.primary else colors.outline, label = "outline")
    val state = stringResource(if (done) R.string.state_done else R.string.state_not_done)
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(fill)
            .border(2.dp, outline, CircleShape)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = onSetDone)
            .semantics {
                contentDescription = name
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = colors.onPrimary,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun TodayScreenPreview() {
    val done = DayMark.DONE
    val open = DayMark.OPEN
    val off = DayMark.NOT_SCHEDULED
    HabitsTheme {
        TodayScreen(
            state = TodayState(
                date = LocalDate.of(2026, 12, 23),
                scheduled = listOf(
                    HabitRow(1, "Read 20 minutes", listOf(done, done, open, done, done, done, open), 3),
                    HabitRow(2, "Write 200 words", listOf(done, done, off, off, done, done, done), 8),
                ),
                notScheduled = listOf(HabitRow(3, "Long run", listOf(off, off, open, off, off, off, off), 0)),
                archived = emptyList(),
                lastDays = listOf(0, 1, 2, 3, 4, 2, 1).mapIndexed { i, n ->
                    DatedShare(LocalDate.of(2026, 12, 17 + i), Share(n, 4))
                },
            ),
            listState = rememberLazyListState(),
            onSetDone = { _, _, _ -> },
            onOpen = {},
            onOpenStatistics = {},
            onAdd = {},
        )
    }
}
