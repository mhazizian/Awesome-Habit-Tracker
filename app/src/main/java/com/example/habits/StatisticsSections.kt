package com.example.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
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
        for (option in Period.offered) {
            HabitsChip(periodName(option), option == period) { onPeriod(option) }
        }
    }
}

@Composable
private fun periodName(period: Period) = stringResource(
    when (period) {
        Period.WEEKS_4, Period.MONTHS_3 -> R.string.period_3_months
        Period.YEAR -> R.string.period_year
        Period.ALL -> R.string.period_all
    },
)

/** Null until worked out for the first time. After that the old ones stay until the new ones are ready. */
@Composable
private fun <T : Any> rememberInBackground(vararg keys: Any?, calculate: () -> T): T? =
    produceState<T?>(null, *keys) { value = withContext(Dispatchers.Default) { calculate() } }.value

/** What a statistics page draws. Only for one habit are there [amounts] or [steps]. */
class PageStatistics(val of: Statistics, val amounts: AmountTotals? = null, val steps: List<Pair<Step, Share>> = emptyList())

@Composable
fun rememberHabitStatistics(history: HabitHistory, period: Period, today: LocalDate): PageStatistics? {
    val firstDay = firstDayOfWeek()
    val calendar = LocalAppSettings.current.calendar
    return rememberInBackground(history, period, today, firstDay, calendar) {
        val statistics = Statistics(listOf(history), period, today, firstDay, calendar)
        PageStatistics(
            statistics,
            if (history.habit.countsAmount) AmountTotals(history, statistics, today) else null,
            stepShares(history, statistics.from, today),
        )
    }
}

/**
 * The charts that one habit and all habits share.
 *
 * @param history the habit, or null for all of them together
 * @param onOpenDay offered for the day selected in the grid
 */
fun LazyListScope.statisticsSections(
    page: PageStatistics,
    today: LocalDate,
    history: HabitHistory? = null,
    onOpenDay: ((LocalDate) -> Unit)? = null,
) {
    val statistics = page.of
    val period = statistics.period
    section("result", period) { ResultSection(statistics, history, page.amounts) }
    if (statistics.trend.recent.due == 0 && statistics.days.none { it.share.due > 0 }) return
    section("pattern", period) {
        // A habit with a number of times a week or month is never missed on a certain weekday, so it has no percentage.
        val bars = if (history?.flexible == true) countBars { statistics.weekdays[it]?.done ?: 0 } else shareBars(statistics.weekdays)
        PatternSection(statistics.days, today, history, bars, MaterialTheme.colorScheme.primary, onOpenDay)
    }
    if (page.steps.isNotEmpty()) section("steps", period) {
        Section(stringResource(R.string.steps)) {
            for ((step, share) in page.steps) {
                val percent = share.reliablePercent
                Meter(
                    step.name.isolated(),
                    if (percent == null) stringResource(R.string.amount_of, amountText(share.done.toDouble()), amountText(share.due.toDouble()))
                    else stringResource(R.string.percent, percent),
                    share.fraction.toFloat(),
                    Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** Only drawn once it is scrolled to. A new [period] forgets the selected day or bar. */
private fun LazyListScope.section(name: String, period: Period, content: @Composable () -> Unit) = item(key = name) {
    key(period) { content() }
    HorizontalDivider()
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp)) {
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

/** The one number that matters most, with what is to be said about it. */
@Composable
private fun Result(number: String, note: String?, color: Color = MaterialTheme.colorScheme.primary) {
    FlowRow(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(number, color = color, style = MaterialTheme.typography.displaySmall)
        if (note != null) Help(note)
    }
}

@Composable
fun changeText(change: Int?): String = when {
    change == null -> stringResource(R.string.change_unknown)
    change > 0 -> pluralStringResource(R.plurals.change_up, change, change)
    change < 0 -> pluralStringResource(R.plurals.change_down, abs(change), abs(change))
    else -> stringResource(R.string.change_none)
}

/** Names a week or month of a trend together with what it shows. */
@Composable
private fun stepText(date: LocalDate, last: Boolean, weeks: Boolean, text: String): String = when {
    last -> stringResource(R.string.labelled, stringResource(if (weeks) R.string.this_week else R.string.this_month), text)
    weeks -> stringResource(R.string.week_of, rememberFormatter("dMMM").format(date), text)
    else -> stringResource(R.string.labelled, rememberFormatter("LLLLyyyy").format(date), text)
}

/** What to write under the first and the last week or month. */
@Composable
private fun stepEnds(dates: List<LocalDate>, weeks: Boolean): Pair<String, String> {
    val first = if (dates.size == 1) "" else rememberFormatter(if (weeks) "dMMM" else "MMMyyyy").format(dates.first())
    return first to stringResource(if (weeks) R.string.this_week else R.string.this_month)
}

/** Such as "24.5 pages a day". */
@Composable
private fun perDayText(amount: Double, unit: String): String =
    if (unit.isEmpty()) stringResource(R.string.per_day, amountText(amount)) else stringResource(R.string.per_day_unit, amountText(amount), unit)

@Composable
private fun ResultSection(statistics: Statistics, history: HabitHistory?, amounts: AmountTotals?) {
    val trend = statistics.trend
    val percent = trend.recent.reliablePercent
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp)) {
        if (trend.recent.due == 0) {
            Help(stringResource(R.string.nothing_to_count))
            return@Column
        }
        Result(
            if (percent == null) stringResource(R.string.done_of, trend.recent.done, trend.recent.due) else stringResource(R.string.percent, percent),
            // Without a percentage there is nothing to compare either.
            if (percent == null || statistics.period == Period.ALL) null else changeText(trend.change),
        )
        val unit = history?.habit?.unit.orEmpty()
        if (amounts != null) {
            val total = amountText(amounts.total)
            Help(stringResource(R.string.amount_total, if (unit.isEmpty()) total else stringResource(R.string.with_unit, total, unit)))
        }
        val points = amounts?.points ?: statistics.points
        if (points.none { it.share != null }) return@Column
        val weeks = statistics.buckets.areWeeks
        val target = history?.habit?.target ?: 1.0
        val top = if (amounts == null) 1.0 else roundTop(maxOf(target, points.maxOf { it.share?.fraction ?: 0.0 }))
        val bars = points.mapIndexed { index, point ->
            val share = point.share
            val text = when {
                share == null -> stringResource(R.string.share_nothing)
                amounts != null -> perDayText((share.fraction * 10).roundToInt() / 10.0, unit)
                else -> shareText(share)
            }.let { if (!point.merged || share == null) it else stringResource(if (weeks) R.string.with_earlier_weeks else R.string.with_earlier_months, it) }
            Bar(share?.let { (it.fraction / top).toFloat() }, stepText(point.date, index == points.lastIndex, weeks, text))
        }
        val before = trend.before.reliablePercent.takeIf { amounts == null && statistics.period != Period.ALL }
        TrendChart(
            bars,
            line = true,
            ends = stepEnds(points.map { it.date }, weeks),
            axis = if (amounts == null) listOf(100, 50, 0).map { stringResource(R.string.percent, it) } else listOf(top, top / 2, 0.0).map { amountText(it) },
            reference = if (amounts != null) (target / top).toFloat() else before?.let { it / 100f },
        )
        when {
            amounts != null -> Help(stringResource(R.string.reference_target, perDayText(target, unit)))
            before != null -> Help(stringResource(R.string.reference_before, before))
        }
    }
}

@Composable
private fun shareBars(weekdays: Map<DayOfWeek, Share>): List<WeekdayBar> {
    val weakest = weakestWeekday(weekdays)
    return weekFrom(firstDayOfWeek()).map { day ->
        val share = weekdays[day] ?: Share(0, 0)
        val percent = share.reliablePercent
        val text = when {
            share.due == 0 -> "–"
            percent == null -> stringResource(R.string.share_short, share.done, share.due)
            else -> stringResource(R.string.percent, percent)
        }
        WeekdayBar(if (percent == null) null else share.fraction.toFloat(), text, strong = day == weakest)
    }
}

/** The weekday with the most stands out, unless all are the same. */
@Composable
private fun countBars(count: (DayOfWeek) -> Int): List<WeekdayBar> {
    val counts = weekFrom(firstDayOfWeek()).map(count)
    val most = counts.max()
    return counts.map {
        WeekdayBar(
            if (it == 0) null else it.toFloat() / most,
            stringResource(R.string.times_short, amountText(it.toDouble())),
            strong = it == most && counts.min() < most,
        )
    }
}

@Composable
private fun PatternSection(
    days: List<DatedShare>,
    today: LocalDate,
    history: HabitHistory?,
    weekdays: List<WeekdayBar>,
    barColor: Color,
    onOpenDay: ((LocalDate) -> Unit)?,
) = Section(stringResource(R.string.pattern)) {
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

    Text(describe(shown), style = MaterialTheme.typography.bodyMedium)
    DayGrid(
        days, shown.date, { selected = it }, { describe(it) }, weekdays, barColor, Modifier.padding(top = 6.dp),
        color = if (history?.avoid == true) ::avoidColor else ::shareColor,
    )
    if (onOpenDay != null) {
        TextButton(onClick = { onOpenDay(shown.date) }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.open_day)) }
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
    section("result", period) { OccurrenceResult(occurrences) }
    section("pattern", period) {
        PatternSection(occurrences.days, today, history, countBars { occurrences.weekdays[it] ?: 0 }, if (occurrences.slipped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, onOpenDay = null)
    }
}

@Composable
private fun OccurrenceResult(occurrences: Occurrences) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp)) {
        Result(
            timesText(occurrences.total),
            if (occurrences.period == Period.ALL) null else occurrenceChange(occurrences),
            if (occurrences.slipped) colors.error else colors.primary,
        )
        val points = occurrences.points
        val weeks = occurrences.buckets.areWeeks
        // Even, so that the middle of the axis is a whole number too.
        val max = occurrences.maxPerPoint
        val top = roundTop(maxOf(2, max ?: 0, points.maxOf { it.count }).toDouble()).toInt().let { it + it % 2 }
        TrendChart(
            points.mapIndexed { index, point ->
                Bar(point.count.toFloat() / top, stepText(point.date, index == points.lastIndex, weeks, timesText(point.count)), alarm = point.count > (max ?: 0))
            },
            line = false,
            ends = stepEnds(points.map { it.date }, weeks),
            axis = listOf(top, top / 2, 0).map { amountText(it.toDouble()) },
            reference = max?.let { it.toFloat() / top },
        )
        if (max != null) Help(stringResource(R.string.reference_limit, amountText(max.toDouble())))
    }
}

@Composable
fun occurrenceChange(occurrences: Occurrences): String {
    val change = occurrences.change
    return when {
        change == null -> stringResource(R.string.change_unknown)
        change > 0 -> pluralStringResource(R.plurals.more_than_before, change, change)
        change < 0 -> pluralStringResource(R.plurals.fewer_than_before, -change, -change)
        else -> stringResource(R.string.change_none)
    }
}
