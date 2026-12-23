package com.example.habits

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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

    HabitColorTheme(habit.color) { Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
            }
            SwipeBox(onSwipeToEnd = onPrevious, onSwipeToStart = onNext) { NameArea(history, onNext, onPrevious) }
            Stats(history, today)
            HorizontalDivider()
            Calendar(history, today, onSetEntry)
            HorizontalDivider()
            PeriodSwitch(period, onPeriod, Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp))
            val histories = remember(history) { listOf(history) }
            if (history.avoid) {
                OccurrenceSections(rememberOccurrences(history, period, today), period, today, history)
            } else {
                StatisticsSections(rememberStatistics(histories, period, today), today, history)
            }
            HorizontalDivider()
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                TextButton(onClick = { onSetArchived(!habit.archived) }) {
                    Text(stringResource(if (habit.archived) R.string.restore else R.string.archive))
                }
                DeleteButton(onClick = { confirmDelete = true })
            }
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
            stringResource(R.string.since, mediumDate(habit.createdOn, LocalConfiguration.current.locales[0])).let {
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
    return weekFrom(firstDayOfWeek(locale))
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
    val locale = LocalConfiguration.current.locales[0]
    val firstDay = firstDayOfWeek(locale)
    val currentMonth = YearMonth.from(today)
    var month by rememberSaveable { mutableStateOf(currentMonth) }
    val title = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "LLLLyyyy"), locale)
    }

    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.format(month),
                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.previous_month))
            }
            IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < currentMonth) {
                Icon(painterResource(R.drawable.ic_next), stringResource(R.string.next_month))
            }
        }
        // Each day announces its full date, so the column headings are only visual.
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clearAndSetSemantics {}) {
            weekFrom(firstDay).forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        monthWeeks(month, firstDay).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    val cell = Modifier.weight(1f).height(48.dp)
                    if (date == null) Spacer(cell) else Day(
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
                        modifier = cell,
                    )
                }
            }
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
            title = mediumDate(entering, locale),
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
    val locale = LocalConfiguration.current.locales[0]
    val done = mark == DayMark.DONE || mark == DayMark.CLEAN && date <= today
    val future = date > today
    val fullDate = remember(date, locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(date)
    }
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
                date.dayOfMonth.toString(),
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
