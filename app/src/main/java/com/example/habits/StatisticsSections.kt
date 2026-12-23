package com.example.habits

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.abs

@Composable
fun rememberStatistics(histories: List<HabitHistory>, period: Period, today: LocalDate): Statistics {
    val firstDay = firstDayOfWeek(LocalConfiguration.current.locales[0])
    return remember(histories, period, today, firstDay) { Statistics(histories, period, today, firstDay) }
}

@Composable
fun PeriodSwitch(period: Period, onPeriod: (Period) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in Period.entries) {
            FilterChip(
                selected = option == period,
                onClick = { onPeriod(option) },
                label = { Text(periodName(option)) },
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = option == period,
                    borderColor = MaterialTheme.colorScheme.outline,
                ),
            )
        }
    }
}

@Composable
private fun periodName(period: Period) = stringResource(
    when (period) {
        Period.WEEKS_4 -> R.string.period_4_weeks
        Period.MONTHS_3 -> R.string.period_3_months
        Period.YEAR -> R.string.period_year
        Period.ALL -> R.string.period_all
    },
)

/**
 * The statistics that one habit and all habits share.
 *
 * @param history the habit, or null for all of them together
 * @param onOpenDay offered for the day selected in the grid
 */
@Composable
fun StatisticsSections(
    statistics: Statistics,
    today: LocalDate,
    history: HabitHistory? = null,
    onOpenDay: ((LocalDate) -> Unit)? = null,
) = key(statistics.period) {
    TrendSection(statistics)
    HorizontalDivider()
    GridSection(statistics, today, history, onOpenDay)
    HorizontalDivider()
    WeekdaySection(statistics, today)
    HorizontalDivider()
    MonthSection(statistics)
    HorizontalDivider()
    if (history == null) PerfectDaysSection(statistics) else StreakSection(statistics)
    HorizontalDivider()
    RecoverySection(statistics.recovery)
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp)) {
        SectionTitle(title)
        content()
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun Fact(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun rememberFormatter(skeleton: String): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, skeleton) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
}

@Composable
fun changeText(change: Int?): String = when {
    change == null -> stringResource(R.string.change_unknown)
    change > 0 -> pluralStringResource(R.plurals.change_up, change, change)
    change < 0 -> pluralStringResource(R.plurals.change_down, abs(change), abs(change))
    else -> stringResource(R.string.change_none)
}

@Composable
private fun TrendSection(statistics: Statistics) = Section(stringResource(R.string.trend)) {
    Fact(stringResource(R.string.labelled, periodName(statistics.period), shareText(statistics.trend.recent)))
    if (statistics.period != Period.ALL) Note(changeText(statistics.trend.change))
    val weeks = statistics.weeks
    if (weeks != null) {
        val formatter = rememberFormatter("dMMM")
        val bars = weeks.map {
            Bar(it.share, stringResource(R.string.week_of, formatter.format(it.date), shareText(it.share)))
        }
        val ends = formatter.format(weeks.first().date) to stringResource(R.string.this_week)
        BarChart(bars, Modifier.padding(top = 18.dp), ends = ends)
        PaleNote(bars.dropLast(1))
    }
}

/** Explains the pale bars when there are any. The current week or month is left out: it is short for an obvious reason. */
@Composable
private fun PaleNote(bars: List<Bar>) {
    if (bars.any { it.share.due > 0 && it.share.reliablePercent == null }) {
        Note(stringResource(R.string.pale_bars, Share.MIN_DAYS), Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun GridSection(
    statistics: Statistics,
    today: LocalDate,
    history: HabitHistory?,
    onOpenDay: ((LocalDate) -> Unit)?,
) = Section(stringResource(R.string.day_by_day)) {
    var selected by rememberSaveable { mutableStateOf(today) }
    val days = statistics.days
    // The selected day can fall outside the period when the date changes.
    val shown = days.find { it.date == selected } ?: days.last()

    @Composable
    fun describe(day: DatedShare) = if (history == null) {
        describeDay(day.date, day.share)
    } else {
        stringResource(
            R.string.labelled,
            rememberFormatter("EEEdMMMyyyy").format(day.date),
            stringResource(markText(history.mark(day.date), isPast = day.date < today)),
        )
    }

    Fact(describe(shown))
    if (onOpenDay != null) {
        TextButton(onClick = { onOpenDay(shown.date) }) { Text(stringResource(R.string.open_day)) }
    }
    DayGrid(days, shown.date, { selected = it }, { describe(it) }, Modifier.padding(top = 8.dp))
}

@Composable
private fun WeekdaySection(statistics: Statistics, today: LocalDate) = Section(stringResource(R.string.weekdays)) {
    val locale = LocalConfiguration.current.locales[0]
    val order = weekFrom(firstDayOfWeek(locale))
    val extremes = extremeWeekdays(statistics.weekdays)
    if (extremes == null) {
        val known = statistics.weekdays.values.count { it.reliablePercent != null }
        Fact(stringResource(if (known < 2) R.string.weekdays_unknown else R.string.weekdays_even))
    } else {
        val (best, weakest) = extremes
        Fact(
            stringResource(
                R.string.weekdays_extremes,
                best.getDisplayName(TextStyle.FULL_STANDALONE, locale),
                weakest.getDisplayName(TextStyle.FULL_STANDALONE, locale),
            ),
        )
    }
    val bars = order.map { day ->
        val share = statistics.weekdays[day] ?: Share(0, 0)
        Bar(
            share,
            stringResource(R.string.labelled, day.getDisplayName(TextStyle.FULL_STANDALONE, locale), shareText(share)),
            day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
        )
    }
    BarChart(bars, Modifier.padding(top = 12.dp), initial = order.indexOf(today.dayOfWeek))
    PaleNote(bars)
}

@Composable
private fun MonthSection(statistics: Statistics) = Section(stringResource(R.string.months)) {
    val formatter = rememberFormatter("LLLLyyyy")
    val months = statistics.months
    val comparison = Trend(recent = months.last().share, before = months[months.lastIndex - 1].share)
    Fact(
        when (val change = comparison.change) {
            null -> stringResource(R.string.month_unknown)
            0 -> stringResource(R.string.month_same)
            else -> pluralStringResource(
                if (change > 0) R.plurals.month_up else R.plurals.month_down,
                abs(change),
                abs(change),
            )
        },
    )
    val bars = months.map {
        Bar(it.share, stringResource(R.string.labelled, formatter.format(it.date), shareText(it.share)))
    }
    val short = rememberFormatter("MMMyyyy")
    val ends = short.format(months.first().date) to stringResource(R.string.this_month)
    BarChart(bars, Modifier.padding(top = 12.dp), ends = ends)
    PaleNote(bars.dropLast(1))
}

@Composable
private fun StreakSection(statistics: Statistics) = Section(stringResource(R.string.streak_history)) {
    val runs = statistics.runs
    if (runs.isEmpty()) {
        Fact(stringResource(R.string.streak_history_none))
        return@Section
    }
    Fact(
        pluralStringResource(
            R.plurals.streak_average,
            runs.size,
            runs.size,
            oneDecimal(runs.sumOf { it.length }.toDouble() / runs.size),
        ),
    )
    for (run in runs.sortedWith(compareByDescending<Run> { it.length }.thenByDescending { it.end }).take(5)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Note(runDates(run), Modifier.weight(1f))
            Text(pluralStringResource(R.plurals.days, run.length, run.length), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun runDates(run: Run): String {
    val formatter = rememberFormatter("dMMMyyyy")
    val start = formatter.format(run.start)
    return when {
        run.ongoing -> stringResource(R.string.date_since, start)
        run.start == run.end -> start
        else -> stringResource(R.string.date_range, start, formatter.format(run.end))
    }
}

@Composable
private fun PerfectDaysSection(statistics: Statistics) = Section(stringResource(R.string.perfect_days)) {
    val share = Share(statistics.perfectDays, statistics.countedDays)
    val percent = share.reliablePercent
    Fact(
        if (percent == null) {
            pluralStringResource(R.plurals.perfect_count, share.due, share.done, share.due)
        } else {
            stringResource(R.string.perfect_share, share.done, share.due, percent)
        },
    )
    Note(stringResource(R.string.perfect_days_help))
    statistics.longestPerfectRun?.let { run ->
        val length = pluralStringResource(R.plurals.days, run.length, run.length)
        Fact(stringResource(R.string.perfect_run, length, runDates(run)))
    }
}

@Composable
private fun RecoverySection(recovery: Recovery) = Section(stringResource(R.string.recovery)) {
    val average = recovery.averageLength
    if (average == null) {
        Fact(stringResource(R.string.recovery_none))
        return@Section
    }
    Fact(pluralStringResource(R.plurals.recovery_next, recovery.misses, recovery.nextTime, recovery.misses))
    if (recovery.misses >= Share.MIN_DAYS) {
        Note(stringResource(R.string.recovery_average, oneDecimal(average)))
    } else {
        Note(stringResource(R.string.recovery_few))
    }
}

@Composable
private fun oneDecimal(value: Double) = String.format(LocalConfiguration.current.locales[0], "%.1f", value)

/** For all habits together: which ones moved the most against the period before. */
@Composable
fun ChangesSection(statistics: Statistics) = Section(stringResource(R.string.changes)) {
    val nothing = when {
        statistics.period == Period.ALL -> R.string.changes_all
        statistics.byHabit.all { it.trend.change == null } -> R.string.changes_unknown
        statistics.improved.isEmpty() && statistics.worsened.isEmpty() -> R.string.changes_none
        else -> null
    }
    if (nothing != null) {
        Fact(stringResource(nothing))
        return@Section
    }
    for ((title, habits) in listOf(R.string.improved to statistics.improved, R.string.worsened to statistics.worsened)) {
        if (habits.isEmpty()) continue
        Note(stringResource(title), Modifier.padding(top = 8.dp))
        for ((habit, trend) in habits) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(habit.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.from_to, trend.before.percent ?: 0, trend.recent.percent ?: 0),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
