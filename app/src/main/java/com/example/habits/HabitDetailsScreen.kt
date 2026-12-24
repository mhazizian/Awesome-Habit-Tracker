package com.example.habits

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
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
    onToggleStep: (date: LocalDate, step: Long) -> Unit,
    onSetNote: (date: LocalDate, text: String) -> Unit,
    onNext: (() -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
) {
    val habit = history.habit
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    /** The day whose note is being written. */
    var notingDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    HabitColorTheme(if (history.avoid) history.color.besideRed() else history.color) { Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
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
            val progress = if (habit.archived) null else history.goalProgress(today)
            if (progress != null) item(key = "goal") {
                GoalSection(progress, habit)
                HorizontalDivider()
            }
            item(key = "calendar") {
                Calendar(history, today, onSetEntry, onToggleStep, onNote = { notingDate = it })
                HorizontalDivider()
            }
            item(key = "notes") {
                Notes(history.notes, today, onOpen = { notingDate = it })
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

    notingDate?.let { date ->
        NoteDialog(
            title = rememberFormatter(MEDIUM_DATE).format(date),
            note = history.notes[date].orEmpty(),
            onSave = {
                onSetNote(date, it)
                notingDate = null
            },
            onDismiss = { notingDate = null },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title, habit.name.isolated())) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = { DeleteButton(onClick = onDelete) },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** The newest first. Other days get a note by holding them in the calendar. */
@Composable
private fun Notes(notes: Map<LocalDate, String>, today: LocalDate, onOpen: (LocalDate) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    val formatter = rememberFormatter(MEDIUM_DATE)
    val sorted = remember(notes) { notes.entries.sortedByDescending { it.key } }
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) { SectionTitle(stringResource(R.string.notes)) }
        for ((date, text) in if (all) sorted else sorted.take(3)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.edit), role = Role.Button) { onOpen(date) }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Help(formatter.format(date))
                Text(text.isolated(), style = MaterialTheme.typography.bodyLarge)
            }
        }
        FlowRow(Modifier.padding(horizontal = 12.dp)) {
            if (today !in notes) TextButton(onClick = { onOpen(today) }) { Text(stringResource(R.string.add_note)) }
            if (!all && sorted.size > 3) TextButton(onClick = { all = true }) { Text(stringResource(R.string.show_all_notes, sorted.size)) }
        }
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
            habit.name.isolated(),
            modifier = Modifier.semantics {
                heading()
                customActions = listOfNotNull(
                    onNext?.let { CustomAccessibilityAction(next) { it(); true } },
                    onPrevious?.let { CustomAccessibilityAction(previous) { it(); true } },
                )
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        if (history.avoid) AvoidHeading(Modifier.padding(vertical = 4.dp))
        if (!history.avoid || habit.archived) Text(
            when {
                habit.archived -> stringResource(R.string.archived)
                habit.type == HabitType.ONCE -> scheduleText(habit.schedule)
                else -> stringResource(R.string.today_subtitle, targetText(habit), scheduleText(habit.schedule))
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        val formatter = rememberFormatter(MEDIUM_DATE)
        val start = formatter.format(habit.createdOn)
        val end = habit.pattern.endsOn?.let(formatter::format)
        Text(
            (if (end == null) stringResource(R.string.since, start) else stringResource(R.string.date_range, start, end)).let {
                if (habit.category.isEmpty()) it else stringResource(R.string.today_subtitle, it, habit.category.isolated())
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (history.reminders.isNotEmpty() && !habit.archived) {
            Text(
                stringResource(R.string.reminder_at, history.reminders.map { reminderText(it) }.joinToString("; ")),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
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
    if (habit.type == HabitType.CHECKLIST) pluralStringResource(R.plurals.steps_count, habit.steps.size, habit.steps.size)
    else if (habit.unit.isEmpty()) stringResource(R.string.per_day, amountText(habit.target))
    else stringResource(R.string.per_day_unit, amountText(habit.target), habit.unit)

@Composable
private fun scheduleText(schedule: Schedule): String {
    val times = schedule.pattern.times
    return when (schedule.pattern.rhythm) {
        Rhythm.WEEKDAYS -> {
            if (schedule.weekdays.size == 7) return stringResource(R.string.every_day)
            val locale = LocalConfiguration.current.locales[0]
            weekFrom(firstDayOfWeek())
                .filter { it in schedule.weekdays }
                .joinToString { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) }
        }
        Rhythm.INTERVAL -> if (times == 1) stringResource(R.string.every_day) else pluralStringResource(R.plurals.every_days, times, times)
        Rhythm.MONTH_DAYS -> {
            val locale = LocalConfiguration.current.locales[0]
            val days = schedule.pattern.monthDays.sorted().joinToString { formatAmount(it.toDouble(), locale) }
            val calendar = schedule.pattern.calendar
            val text = pluralStringResource(R.plurals.on_month_days, schedule.pattern.monthDays.size, days)
            // Only worth a word when it is not the one that dates are shown in.
            if (calendar == LocalAppSettings.current.calendar) text else stringResource(R.string.in_calendar, text, calendarName(calendar))
        }
        Rhythm.PER_WEEK -> pluralStringResource(R.plurals.times_a_week, times, times)
        Rhythm.PER_MONTH -> pluralStringResource(R.plurals.times_a_month, times, times)
    }
}

@Composable
fun calendarName(calendar: HabitCalendar): String = stringResource(
    when (calendar) {
        HabitCalendar.GREGORIAN -> R.string.calendar_gregorian
        HabitCalendar.JALALI -> R.string.calendar_jalali
    },
)

@Composable
private fun Stats(history: HabitHistory, today: LocalDate) {
    val streaks = remember(history, today) { history.streaks(today) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (history.avoid) {
            val times = history.amounts.filterKeys { it <= today }.values.sumOf { it.amount }.toInt()
            val colors = MaterialTheme.colorScheme
            val color = if (history.mark(today) == DayMark.OCCURRED) colors.error else if (streaks.current > 0) colors.primary else colors.onSurface
            Stat(streaks.current, R.string.current_without, Modifier.weight(1f), color)
            Stat(streaks.longest, R.string.longest_without, Modifier.weight(1f))
            Stat(times, R.string.times_in_total, Modifier.weight(1f))
        } else {
            val (current, longest) = when (history.streakUnit) {
                StreakUnit.DAYS -> R.string.current_streak to R.string.longest_streak
                StreakUnit.WEEKS -> R.string.current_streak_weeks to R.string.longest_streak_weeks
                StreakUnit.MONTHS -> R.string.current_streak_months to R.string.longest_streak_months
            }
            Stat(streaks.current, current, Modifier.weight(1f))
            Stat(streaks.longest, longest, Modifier.weight(1f))
            Stat(history.done.count { it <= today }, R.string.days_done, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: Int, @StringRes label: Int, modifier: Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(amountText(value.toDouble()), color = color, style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Calendar(
    history: HabitHistory,
    today: LocalDate,
    onSetEntry: (LocalDate, DayEntry?) -> Unit,
    onToggleStep: (LocalDate, Long) -> Unit,
    onNote: (LocalDate) -> Unit,
) {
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
                onNote = { onNote(date) },
                modifier = modifier,
            )
        }
        Text(
            stringResource(
                when (habit.type) {
                    HabitType.CHECKLIST -> R.string.calendar_help_checklist
                    HabitType.ONCE -> R.string.calendar_help
                    HabitType.AVOID -> R.string.calendar_help_avoid
                    else -> R.string.calendar_help_amount
                },
            ) + " " + stringResource(R.string.calendar_help_note),
            modifier = Modifier.padding(start = 12.dp, top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    val entering = enteringDate
    if (entering != null && habit.type == HabitType.CHECKLIST) {
        ChecklistDialog(
            title = rememberFormatter(MEDIUM_DATE).format(entering),
            steps = habit.steps,
            checked = history.amounts[entering]?.steps.orEmpty(),
            onToggle = { onToggleStep(entering, it) },
            onDismiss = { enteringDate = null },
        )
    } else if (entering != null) {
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
    DayMark.FREE -> R.string.state_not_done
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

/** Uses the same marks as the dots on the Today screen: filled = done, ring = missed, grey = skipped, outlined in colour = today.
 * Habits to avoid have squares: pale = without, red = it happened. */
@Composable
private fun Day(
    date: LocalDate,
    history: HabitHistory,
    today: LocalDate,
    onTap: () -> Unit,
    onNote: () -> Unit,
    modifier: Modifier,
) {
    val note = history.notes[date]
    val mark = history.mark(date)
    val colors = MaterialTheme.colorScheme
    val done = mark == DayMark.DONE
    val clean = mark == DayMark.CLEAN && date <= today
    val happened = mark == DayMark.OCCURRED
    val shape = if (history.avoid) RoundedCornerShape(10.dp) else CircleShape
    val future = date > today
    val fullDate = rememberFormatter(FULL_DATE).format(date)
    val state = dayText(history, date, today).let { if (note == null) it else stringResource(R.string.state_with_note, it, note) }
    val noteLabel = stringResource(R.string.note)
    val once = history.habit.type == HabitType.ONCE
    val ring = when {
        date == today -> Modifier.border(2.dp, if (happened) colors.error else colors.primary, if (history.avoid) RoundedCornerShape(12.dp) else shape)
        mark == DayMark.OPEN && !future -> Modifier.border(1.5.dp, colors.outline, CircleShape)
        else -> Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                enabled = !future,
                role = if (once) Role.Checkbox else Role.Button,
                onLongClickLabel = noteLabel,
                onLongClick = onNote,
                onClick = onTap,
            )
            .semantics {
                contentDescription = fullDate
                stateDescription = state
                if (once) toggleableState = ToggleableState(done)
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
                        happened -> colors.error
                        clean -> colors.primaryContainer
                        mark == DayMark.SKIPPED -> colors.outlineVariant
                        (mark == DayMark.OPEN || mark == DayMark.FREE) && history.fraction(date) > 0 -> colors.primaryContainer
                        else -> Color.Transparent
                    },
                    shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                amountText(LocalAppSettings.current.calendar.dayOfMonth(date).toDouble()),
                modifier = Modifier.clearAndSetSemantics {},
                color = when {
                    done -> colors.onPrimary
                    happened -> colors.onError
                    clean -> colors.onPrimaryContainer
                    future -> colors.onSurfaceVariant.copy(alpha = 0.55f)
                    mark == DayMark.NOT_SCHEDULED || mark == DayMark.FREE -> colors.onSurfaceVariant
                    else -> colors.onSurface
                },
                fontWeight = if (happened) FontWeight.Bold else null,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // In the corner, where it is clear of the circle.
        if (note != null) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(7.dp).background(colors.onSurface, CircleShape))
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
            onToggleStep = { _, _ -> },
            onSetNote = { _, _ -> },
        )
    }
}
