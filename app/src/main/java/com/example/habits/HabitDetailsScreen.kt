package com.example.habits

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

@Composable
fun HabitDetailsScreen(
    history: HabitHistory,
    today: LocalDate,
    period: Period,
    onPeriod: (Period) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onSetEntry: (date: LocalDate, entry: DayEntry?) -> Unit,
    onSetArchived: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onNext: (() -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
) {
    val habit = history.habit
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    HabitColorTheme(history.color) { Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        val histories = remember(history) { listOf(history) }
        val statistics = if (history.avoid) null else rememberStatistics(histories, period, today)
        val occurrences = if (history.avoid) rememberOccurrences(history, period, today) else null
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "top") { Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
            } }
            item(key = "name") { SwipeBox(onSwipeToEnd = onPrevious, onSwipeToStart = onNext) { NameArea(history, onNext, onPrevious) } }
            item(key = "streaks") {
                Stats(history, today)
                HorizontalDivider()
            }
            item(key = "calendar") {
                Calendar(history, today, onSetEntry)
                HorizontalDivider()
            }
            item(key = "period") {
                PeriodSwitch(period, onPeriod, Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp))
            }
            if (occurrences != null) occurrenceSections(occurrences, today, history)
            if (statistics != null) statisticsSections(statistics, today, history)
            // Not before the rest, or it would jump down.
            if (occurrences != null || statistics != null) item(key = "manage") { FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                TextButton(onClick = { onSetArchived(!habit.archived) }) {
                    Text(stringResource(if (habit.archived) R.string.restore else R.string.archive))
                }
                DeleteButton(onClick = { confirmDelete = true })
            } }
        }
    } }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title, habit.name)) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = { DeleteButton(onClick = onDelete) },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Swiping it opens the next or previous habit; screen readers get the same as actions of the name. */
@Composable
private fun NameArea(history: HabitHistory, onNext: (() -> Unit)?, onPrevious: (() -> Unit)?) {
    val habit = history.habit
    val next = stringResource(R.string.next_habit)
    val previous = stringResource(R.string.previous_habit)
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text(
            habit.name,
            modifier = Modifier.semantics {
                heading()
                customActions = listOfNotNull(
                    onNext?.let { CustomAccessibilityAction(next) { it(); true } },
                    onPrevious?.let { CustomAccessibilityAction(previous) { it(); true } },
                )
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            when {
                habit.archived -> stringResource(R.string.archived)
                history.avoid -> stringResource(R.string.type_avoid)
                habit.type == HabitType.ONCE -> scheduleText(habit.weekdays)
                else -> stringResource(R.string.today_subtitle, targetText(habit), scheduleText(habit.weekdays))
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(R.string.since, rememberFormatter(MEDIUM_DATE).format(habit.createdOn)).let {
                if (habit.category.isEmpty()) it else stringResource(R.string.today_subtitle, it, habit.category)
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun DeleteButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Text(stringResource(R.string.delete))
    }
}

@Composable
private fun targetText(habit: Habit): String =
    if (habit.unit.isEmpty()) stringResource(R.string.per_day, amountText(habit.target))
    else stringResource(R.string.per_day_unit, amountText(habit.target), habit.unit)

@Composable
private fun scheduleText(weekdays: Set<DayOfWeek>): String {
    if (weekdays.size == 7) return stringResource(R.string.every_day)
    val locale = LocalConfiguration.current.locales[0]
    return weekFrom(firstDayOfWeek())
        .filter { it in weekdays }
        .joinToString { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) }
}

@Composable
private fun Stats(history: HabitHistory, today: LocalDate) {
    val streaks = remember(history, today) { history.streaks(today) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (history.avoid) {
            val times = history.amounts.filterKeys { it <= today }.values.sumOf { it.amount }.toInt()
            Stat(streaks.current, R.string.current_without, Modifier.weight(1f))
            Stat(streaks.longest, R.string.longest_without, Modifier.weight(1f))
            Stat(times, R.string.times_in_total, Modifier.weight(1f))
        } else {
            Stat(streaks.current, R.string.current_streak, Modifier.weight(1f))
            Stat(streaks.longest, R.string.longest_streak, Modifier.weight(1f))
            Stat(history.done.count { it <= today }, R.string.days_done, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: Int, @StringRes label: Int, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Calendar(history: HabitHistory, today: LocalDate, onSetEntry: (LocalDate, DayEntry?) -> Unit) {
    var enteringDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val habit = history.habit
    var month by rememberSaveable { mutableStateOf(today) }

    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
        MonthView(month, today, onShow = { month = it }) { date, modifier ->
            Day(
                date = date,
                history = history,
                today = today,
                onTap = {
                    when {
                        habit.type != HabitType.ONCE -> enteringDate = date
                        date in history.done -> onSetEntry(date, null)
                        else -> onSetEntry(date, DayEntry.Amount(1.0))
                    }
                },
                modifier = modifier,
            )
        }
        Text(
            stringResource(
                when (habit.type) {
                    HabitType.ONCE -> R.string.calendar_help
                    HabitType.AVOID -> R.string.calendar_help_avoid
                    else -> R.string.calendar_help_amount
                },
            ),
            modifier = Modifier.padding(start = 12.dp, top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    val entering = enteringDate
    if (entering != null) {
        AmountDialog(
            title = rememberFormatter(MEDIUM_DATE).format(entering),
            type = habit.type,
            unit = habit.unit,
            amount = history.amount(entering),
            onSave = {
                // A day keeps the target it had.
                onSetEntry(entering, DayEntry.Amount(it, history.amounts[entering]?.target ?: habit.target))
                enteringDate = null
            },
            onDismiss = { enteringDate = null },
        )
    }
}

@StringRes
fun markText(mark: DayMark, isPast: Boolean): Int = when (mark) {
    DayMark.DONE -> R.string.state_done
    DayMark.NOT_SCHEDULED -> R.string.state_not_scheduled
    DayMark.SKIPPED -> R.string.state_skipped
    DayMark.OPEN -> if (isPast) R.string.state_missed else R.string.state_not_done
    DayMark.CLEAN -> R.string.state_clean
    DayMark.OCCURRED -> R.string.state_occurred
}

/** Such as "Missed", or "3 of 8 glasses" when an amount is recorded. */
@Composable
fun dayText(history: HabitHistory, date: LocalDate, today: LocalDate): String {
    val recorded = history.amounts[date]
    return if (recorded == null || history.habit.type == HabitType.ONCE) {
        stringResource(markText(history.mark(date), isPast = date < today))
    } else {
        progressText(history.habit.type, recorded.amount, recorded.target, history.habit.unit)
    }
}

/** Uses the same marks as the dots on the Today screen: filled = done, ring = missed, grey = skipped, outlined in colour = today. */
@Composable
private fun Day(
    date: LocalDate,
    history: HabitHistory,
    today: LocalDate,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val mark = history.mark(date)
    val colors = MaterialTheme.colorScheme
    val done = mark == DayMark.DONE || mark == DayMark.CLEAN && date <= today
    val future = date > today
    val fullDate = rememberFormatter(FULL_DATE).format(date)
    val state = dayText(history, date, today)
    val ring = when {
        mark == DayMark.OCCURRED -> Modifier.border(2.5.dp, colors.error, CircleShape)
        date == today -> Modifier.border(2.dp, colors.primary, CircleShape)
        mark == DayMark.OPEN && !future -> Modifier.border(1.5.dp, colors.outline, CircleShape)
        else -> Modifier
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(
                if (history.habit.type == HabitType.ONCE) {
                    Modifier.toggleable(value = done, enabled = !future, role = Role.Checkbox) { onTap() }
                } else {
                    Modifier.clickable(enabled = !future, role = Role.Button, onClick = onTap)
                },
            )
            .semantics {
                contentDescription = fullDate
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = ring
                .padding(if (date == today) 4.dp else 0.dp)
                .size(if (date == today) 32.dp else 40.dp)
                .background(
                    when {
                        done -> colors.primary
                        mark == DayMark.SKIPPED -> colors.outlineVariant
                        mark == DayMark.OPEN && history.fraction(date) > 0 -> colors.primaryContainer
                        else -> Color.Transparent
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                LocalAppSettings.current.calendar.dayOfMonth(date).toString(),
                modifier = Modifier.clearAndSetSemantics {},
                color = when {
                    done -> colors.onPrimary
                    future -> colors.onSurfaceVariant.copy(alpha = 0.55f)
                    mark == DayMark.NOT_SCHEDULED -> colors.onSurfaceVariant
                    else -> colors.onSurface
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun HabitDetailsScreenPreview() {
    val today = LocalDate.of(2026, 12, 23)
    HabitsTheme {
        HabitDetailsScreen(
            history = HabitHistory(
                Habit(1, "Read 20 minutes", DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY, today.minusDays(15)),
                done = setOf(1L, 2L, 4L, 5L, 6L, 9L).map(today::minusDays).toSet(),
                pastSchedules = emptyList(),
            ),
            today = today,
            period = Period.MONTHS_3,
            onPeriod = {},
            onBack = {},
            onEdit = {},
            onSetEntry = { _, _ -> },
            onSetArchived = {},
            onDelete = {},
        )
    }
}
