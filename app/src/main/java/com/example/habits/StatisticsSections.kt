package com.example.habits

import androidx.annotation.PluralsRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberStatistics(histories: List<HabitHistory>, period: Period, today: LocalDate): Statistics? {
    val firstDay = firstDayOfWeek()
    val calendar = LocalAppSettings.current.calendar
    return rememberInBackground(histories, period, today, firstDay, calendar) { Statistics(histories, period, today, firstDay, calendar) }
}

@Composable
fun PeriodSwitch(period: Period, onPeriod: (Period) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in Period.entries) {
            HabitsChip(periodName(option), option == period) { onPeriod(option) }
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

/** Null until worked out for the first time. After that the old ones stay until the new ones are ready. */
@Composable
private fun <T : Any> rememberInBackground(vararg keys: Any?, calculate: () -> T): T? =
    produceState<T?>(null, *keys) { value = withContext(Dispatchers.Default) { calculate() } }.value

/**
 * The statistics that one habit and all habits share.
 *
 * @param history the habit, or null for all of them together
 * @param onOpenDay offered for the day selected in the grid
 */
fun LazyListScope.statisticsSections(
    statistics: Statistics,
    today: LocalDate,
    history: HabitHistory? = null,
    onOpenDay: ((LocalDate) -> Unit)? = null,
) {
    val period = statistics.period
    section("trend", period) { TrendSection(statistics) }
    if (history != null && history.habit.type == HabitType.CHECKLIST) section("steps", period) { StepSection(history, statistics.from, today) }
    if (history != null && history.habit.countsAmount) section("amounts", period) {
        AmountSection(remember(history, statistics, today) { AmountTotals(history, statistics.from, today) }, history)
    }
    section("grid", period) { GridSection(statistics.days, today, history, onOpenDay) }
    section("weekdays", period) {
        if (history?.flexible == true) {
            // Never missed on a certain weekday, so there is no percentage.
            val order = weekFrom(firstDayOfWeek())
            WeekdayCounts(order.map { statistics.weekdays[it]?.done ?: 0 }, order, today)
        } else {
            WeekdaySection(statistics, today)
        }
    }
    section("months", period) { MonthSection(statistics) }
    section("runs", period) {
        if (history == null) PerfectDaysSection(statistics)
        else RunSection(stringResource(R.string.streak_history), statistics.runs, streakAverage(history.streakUnit), history.streakUnit)
    }
    if (history?.flexible != true) section("recovery", period) { RecoverySection(statistics.recovery) }
}

/** Only drawn once it is scrolled to. A new [period] forgets the selected day or bar. */
private fun LazyListScope.section(name: String, period: Period, content: @Composable () -> Unit) = item(key = name) {
    key(period) { content() }
    HorizontalDivider()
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
    if (bars.any { it.pale }) {
        Note(stringResource(R.string.pale_bars, Share.MIN_DAYS), Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun GridSection(
    days: List<DatedShare>,
    today: LocalDate,
    history: HabitHistory?,
    onOpenDay: ((LocalDate) -> Unit)?,
) = Section(stringResource(R.string.day_by_day)) {
    var selected by rememberSaveable { mutableStateOf(today) }
    // The selected day can fall outside the period when the date changes.
    val shown = days.find { it.date == selected } ?: days.last()

    @Composable
    fun describe(day: DatedShare) = if (history == null) {
        describeDay(day.date, day.share)
    } else {
        stringResource(
            R.string.labelled,
            rememberFormatter("EEEdMMMyyyy").format(day.date),
            dayText(history, day.date, today),
        )
    }

    Fact(describe(shown))
    if (onOpenDay != null) {
        TextButton(onClick = { onOpenDay(shown.date) }) { Text(stringResource(R.string.open_day)) }
    }
    DayGrid(
        days, shown.date, { selected = it }, { describe(it) }, Modifier.padding(top = 8.dp),
        color = if (history?.avoid == true) ::avoidColor else ::shareColor,
    )
}

@Composable
private fun WeekdaySection(statistics: Statistics, today: LocalDate) = Section(stringResource(R.string.weekdays)) {
    val locale = LocalConfiguration.current.locales[0]
    val order = weekFrom(firstDayOfWeek())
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
private fun RunSection(
    title: String,
    runs: List<Run>,
    @PluralsRes average: Int,
    unit: StreakUnit = StreakUnit.DAYS,
) = Section(title) {
    if (runs.isEmpty()) {
        Fact(stringResource(R.string.streak_history_none))
        return@Section
    }
    Fact(
        pluralStringResource(
            average,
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
            Text(lengthText(run.length, unit), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun lengthText(length: Int, unit: StreakUnit): String {
    val text = when (unit) {
        StreakUnit.DAYS -> R.plurals.days
        StreakUnit.WEEKS -> R.plurals.weeks
        StreakUnit.MONTHS -> R.plurals.months_long
    }
    return pluralStringResource(text, length, length)
}

@PluralsRes
private fun streakAverage(unit: StreakUnit) = when (unit) {
    StreakUnit.DAYS -> R.plurals.streak_average
    StreakUnit.WEEKS -> R.plurals.streak_average_weeks
    StreakUnit.MONTHS -> R.plurals.streak_average_months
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

/** The total, the average and the best day of a habit with a count or an amount. */
@Composable
private fun AmountSection(totals: AmountTotals, history: HabitHistory) = Section(stringResource(R.string.amounts)) {
    val habit = history.habit
    val average = if (history.flexible) R.string.amount_average_flexible else R.string.amount_average
    @Composable
    fun withUnit(amount: Double) =
        if (habit.unit.isEmpty()) amountText(amount) else stringResource(R.string.with_unit, amountText(amount), habit.unit)

    Fact(stringResource(R.string.amount_total, withUnit(totals.total)))
    Note(totals.average?.let { stringResource(average, withUnit(it)) } ?: stringResource(R.string.average_unknown))
    totals.best?.let { (date, amount) ->
        Note(stringResource(R.string.amount_best, withUnit(amount), rememberFormatter("dMMMyyyy").format(date)))
    }
}

/** Which steps of a checklist are often left out. */
@Composable
private fun StepSection(history: HabitHistory, from: LocalDate, today: LocalDate) = Section(stringResource(R.string.steps)) {
    val checked = remember(history, from, today) { history.amounts.filterKeys { it in from..today }.values.map { it.steps } }
    for (step in history.habit.steps) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(step.name.isolated(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Fact(timesText(checked.count { step.id in it }))
        }
    }
}

@Composable
fun rememberOccurrences(history: HabitHistory, period: Period, today: LocalDate): Occurrences? {
    val firstDay = firstDayOfWeek()
    val calendar = LocalAppSettings.current.calendar
    return rememberInBackground(history, period, today, firstDay, calendar) { Occurrences(history, period, today, firstDay, calendar) }
}

/** Instead of [statisticsSections] for a habit to avoid: how often it happened, without a percentage. */
fun LazyListScope.occurrenceSections(occurrences: Occurrences, today: LocalDate, history: HabitHistory) {
    val period = occurrences.period
    section("trend", period) { OccurrenceTrend(occurrences) }
    section("grid", period) { GridSection(occurrences.days, today, history, onOpenDay = null) }
    section("weekdays", period) {
        val order = weekFrom(firstDayOfWeek())
        WeekdayCounts(order.map { occurrences.weekdays[it] ?: 0 }, order, today)
    }
    section("months", period) { OccurrenceMonths(occurrences) }
    section("runs", period) { RunSection(stringResource(R.string.times_without), occurrences.runs, R.plurals.without_average) }
}

@Composable
private fun OccurrenceTrend(occurrences: Occurrences) {
    val period = occurrences.period
    val dayMonth = rememberFormatter("dMMM")
    Section(stringResource(R.string.trend)) {
        Fact(stringResource(R.string.labelled, periodName(period), timesText(occurrences.total)))
        if (period != Period.ALL) {
            val change = occurrences.before?.let { occurrences.total - it }
            Note(
                when {
                    change == null -> stringResource(R.string.change_unknown)
                    change > 0 -> pluralStringResource(R.plurals.more_than_before, change, change)
                    change < 0 -> pluralStringResource(R.plurals.fewer_than_before, -change, -change)
                    else -> stringResource(R.string.change_none)
                },
            )
        }
        Note(lastTimeText(occurrences.daysSinceLast))
        occurrences.weeks?.let { weeks ->
            CountChart(
                weeks.map { it.count },
                weeks.map { stringResource(R.string.week_of, dayMonth.format(it.date), timesText(it.count)) },
                ends = dayMonth.format(weeks.first().date) to stringResource(R.string.this_week),
            )
        }
    }
}

@Composable
private fun WeekdayCounts(counts: List<Int>, order: List<DayOfWeek>, today: LocalDate) {
    val locale = LocalConfiguration.current.locales[0]
    Section(stringResource(R.string.weekdays)) {
        CountChart(
            counts,
            order.mapIndexed { index, day ->
                stringResource(R.string.labelled, day.getDisplayName(TextStyle.FULL_STANDALONE, locale), timesText(counts[index]))
            },
            labels = order.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) },
            initial = order.indexOf(today.dayOfWeek),
        )
    }
}

@Composable
private fun OccurrenceMonths(occurrences: Occurrences) {
    val monthYear = rememberFormatter("MMMyyyy")
    val fullMonth = rememberFormatter("LLLLyyyy")
    Section(stringResource(R.string.months)) {
        val months = occurrences.months
        CountChart(
            months.map { it.count },
            months.map { stringResource(R.string.labelled, fullMonth.format(it.date), timesText(it.count)) },
            ends = monthYear.format(months.first().date) to stringResource(R.string.this_month),
        )
    }
}

@Composable
fun lastTimeText(daysSince: Int?): String = when (daysSince) {
    null -> stringResource(R.string.last_time_never)
    0 -> stringResource(R.string.last_time_today)
    else -> pluralStringResource(R.plurals.last_time, daysSince, daysSince)
}

/** Red bars for how often something to avoid happened, with an axis that ends on an even one so that its middle is whole too. */
@Composable
private fun CountChart(
    counts: List<Int>,
    descriptions: List<String>,
    labels: List<String>? = null,
    initial: Int = counts.lastIndex,
    ends: Pair<String, String>? = null,
) {
    val top = maxOf(2, (counts.maxOrNull() ?: 0).let { it + it % 2 })
    val bars = counts.mapIndexed { index, count -> Bar(count.toFloat() / top, descriptions[index], labels?.get(index)) }
    val axis = listOf(top, top / 2, 0).map { amountText(it.toDouble()) }
    val colors = MaterialTheme.colorScheme
    MaterialTheme(colors.copy(primary = colors.error, primaryContainer = colors.errorContainer)) {
        BarChart(bars, Modifier.padding(top = 12.dp), initial, ends, axis)
    }
}

/** For all habits together. */
@Composable
fun CategorySection(statistics: Statistics) = Section(stringResource(R.string.by_category)) {
    for ((category, trend) in statistics.byCategory) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) {}) {
            Fact(category.ifEmpty { stringResource(R.string.no_category) })
            Note(shareText(trend.recent))
            if (statistics.period != Period.ALL) Note(changeText(trend.change))
        }
    }
}

/** For all habits together: the ones to avoid, which have no percentage. */
@Composable
fun AvoidSection(histories: List<HabitHistory>, period: Period, today: LocalDate, onOpen: (habitId: Long) -> Unit) {
    AvoidHeading(Modifier.padding(horizontal = 24.dp).padding(top = 18.dp))
    for (history in histories) {
        val occurrences = rememberOccurrences(history, period, today) ?: continue
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.open_details)) { onOpen(history.habit.id) }
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(history.habit.name.isolated(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    timesText(occurrences.total),
                    color = if (occurrences.total > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Note(lastTimeText(occurrences.daysSinceLast))
        }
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
                Text(habit.name.isolated(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.from_to, trend.before.percent ?: 0, trend.recent.percent ?: 0),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
