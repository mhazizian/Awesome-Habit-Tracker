package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Whole weeks, so that every weekday weighs the same. */
enum class Period(val days: Long?) {
    /** No longer offered. It stays because Android can bring back a page that an older version was left with. */
    WEEKS_4(28),
    MONTHS_3(91),
    YEAR(364),
    ALL(null);

    companion object {
        val offered = entries - WEEKS_4
    }
}

/** Both ends included. LocalDate.datesUntil needs Android 14. */
fun dates(from: LocalDate, to: LocalDate): List<LocalDate> =
    (0..ChronoUnit.DAYS.between(from, to)).map(from::plusDays)

/** Scheduled days done in a row, not counting skipped days in between, or weeks or months. [ongoing] ones can still grow. */
data class Run(val start: LocalDate, val end: LocalDate, val length: Int, val ongoing: Boolean = false)

/** Days with true add to a run, days with false end it, and days with null do neither. */
fun runs(days: Iterable<Pair<LocalDate, Boolean?>>): List<Run> {
    val finished = mutableListOf<Run>()
    var run: Run? = null
    for ((date, done) in days) {
        when (done) {
            true -> run = run?.copy(end = date, length = run.length + 1) ?: Run(date, date, 1)
            false -> {
                run?.let(finished::add)
                run = null
            }
            null -> Unit
        }
    }
    return finished + listOfNotNull(run?.copy(ongoing = true))
}

/** The first day on which anything was due or done. */
fun firstDay(histories: List<HabitHistory>, today: LocalDate): LocalDate =
    minOf(today, histories.minOfOrNull { minOf(it.habit.createdOn, it.done.minOrNull() ?: today) } ?: today)

/** The weeks or months that a trend is drawn in. The last one is the current one. */
class Buckets(private val inWeeks: Boolean, from: LocalDate, private val firstDayOfWeek: DayOfWeek, private val calendar: HabitCalendar) {
    /** The first day of the first one, which can be before the period. */
    val first: LocalDate = start(from)

    /** What came before, for points with too few days of their own. */
    val earliest: LocalDate = if (inWeeks) first.minusWeeks(8) else calendar.previousMonth(calendar.previousMonth(calendar.previousMonth(first)))

    val areWeeks get() = inWeeks

    fun start(date: LocalDate): LocalDate =
        if (inWeeks) date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)) else calendar.monthStart(date)

    fun next(start: LocalDate): LocalDate = if (inWeeks) start.plusWeeks(1) else calendar.nextMonth(start)
}

/** Weeks for a short time, also when that is all there is. Otherwise months. */
fun bucketsOf(period: Period, from: LocalDate, today: LocalDate, firstDayOfWeek: DayOfWeek, calendar: HabitCalendar) =
    Buckets(from > today.minusDays(Period.MONTHS_3.days!!), from, firstDayOfWeek, calendar)

/**
 * One week or month of a trend. Null when nothing was due in it, or when too little is known.
 *
 * @param merged whether earlier ones were taken along, because it has fewer than [Share.MIN_DAYS] days of its own
 */
data class TrendPoint(val date: LocalDate, val share: Share?, val merged: Boolean = false)

/** Every point has at least [Share.MIN_DAYS] days behind it, so that the line does not jump because of a single one. */
fun trendPoints(days: List<DatedShare>, buckets: Buckets): List<TrendPoint> {
    val parts = days.groupBy { buckets.start(it.date) }.map { (start, inside) -> DatedShare(start, inside.total()) }
    return parts.indices.filter { parts[it].date >= buckets.first }.map { index ->
        val own = parts[index].share
        var share = own
        var before = index - 1
        while (share.due < Share.MIN_DAYS && before >= 0) share += parts[before--].share
        TrendPoint(parts[index].date, share.takeIf { own.due > 0 && it.due >= Share.MIN_DAYS }, merged = share.due > own.due)
    }
}

data class HabitTrend(val habit: Habit, val trend: Trend, val color: HabitColor = HabitColor.SAFFRON, val points: List<TrendPoint> = emptyList())

/** Everything the statistics show about [histories] in one [period] ending today. */
class Statistics(
    histories: List<HabitHistory>,
    val period: Period,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    calendar: HabitCalendar = HabitCalendar.GREGORIAN,
) {
    val from: LocalDate = period.days?.let { today.minusDays(it - 1) } ?: firstDay(histories, today)
    val buckets = bucketsOf(period, from, today, firstDayOfWeek, calendar)

    /** One share per day of the period. Today shows the progress so far. */
    val days: List<DatedShare> = dates(from, today).map { DatedShare(it, share(histories, it, it, today, countOpenToday = true)) }

    /** Against the period of the same length before it, which "everything" does not have. */
    val trend: Trend = trendOf(histories, today)

    /** With what whole weeks and months lacked of their number of times. An open today is left out. */
    private val dailyOf: Map<Long, List<DatedShare>> = histories.associate { history ->
        history.habit.id to dates(buckets.earliest, today).map { DatedShare(it, share(listOf(history), it, it, today, countPeriods = true)) }
    }

    val points: List<TrendPoint> = trendPoints(
        dates(buckets.earliest, today).mapIndexed { index, date ->
            DatedShare(date, dailyOf.values.fold(Share(0, 0)) { sum, days -> sum + days[index].share })
        },
        buckets,
    )

    /** An open today is left out. */
    val weekdays: Map<DayOfWeek, Share> = dates(from, today)
        .map { DatedShare(it, if (it == today) share(histories, it, it, today) else days[ChronoUnit.DAYS.between(from, it).toInt()].share) }
        .groupBy { it.date.dayOfWeek }
        .mapValues { (_, days) -> days.total() }

    /** Active habits, the best first. Without enough days a habit comes last. Those to avoid have no share. */
    val byHabit: List<HabitTrend> = histories.filterNot { it.habit.archived || it.avoid }
        .map { HabitTrend(it.habit, trendOf(listOf(it), today), it.color, trendPoints(dailyOf.getValue(it.habit.id), buckets)) }
        .sortedByDescending { it.trend.recent.reliablePercent ?: -1 }

    private fun trendOf(histories: List<HabitHistory>, today: LocalDate) = Trend(
        recent = share(histories, from, today, today, countPeriods = true),
        before = period.days?.let { share(histories, from.minusDays(it), from.minusDays(1), today, countPeriods = true) } ?: Share(0, 0),
    )
}

private fun List<DatedShare>.total() = fold(Share(0, 0)) { sum, day -> sum + day.share }

/**
 * The days that an average is taken over: those it was due, or done without being due. Today only counts once it is
 * done. With a number of times a week or month: days with an entry.
 */
private fun HabitHistory.countedDays(from: LocalDate, today: LocalDate): List<LocalDate> = dates(from, today).filter {
    when (mark(it)) {
        DayMark.DONE -> true
        DayMark.OPEN -> it != today
        DayMark.FREE -> it != today && amount(it) > 0
        else -> false
    }
}

/** How much of a habit with a count or an amount was done in the period of [statistics]. */
class AmountTotals(history: HabitHistory, statistics: Statistics, today: LocalDate) {
    val total: Double = history.amounts.filterKeys { it in statistics.from..today }.values.sumOf { it.amount }

    /** Here a share is the amounts of its days added up, so that its fraction is the average of a day. */
    val points: List<TrendPoint> = history.countedDays(statistics.buckets.earliest, today).toSet().let { counted ->
        trendPoints(
            dates(statistics.buckets.earliest, today).map { DatedShare(it, if (it in counted) Share(0, 1, history.amount(it)) else Share(0, 0)) },
            statistics.buckets,
        )
    }
}

/** On how many of the days each step of a checklist was checked, the least first. */
fun stepShares(history: HabitHistory, from: LocalDate, today: LocalDate): List<Pair<Step, Share>> {
    val days = history.countedDays(from, today)
    return history.habit.steps
        .map { step -> step to Share(days.count { step.id in history.amounts[it]?.steps.orEmpty() }, days.size) }
        .sortedBy { it.second.fraction }
}

/** The lowest of 1, 2, 3, 4, 5, 6 and 8 times a power of ten that is not below [value], so that an axis has round numbers. */
fun roundTop(value: Double): Double {
    var power = 1.0
    while (power * 10 < value) power *= 10
    while (value > 0 && power >= value) power /= 10
    return listOf(1, 2, 3, 4, 5, 6, 8, 10).map { it * power }.firstOrNull { it >= value - 1e-9 } ?: (10 * power)
}

data class DatedCount(val date: LocalDate, val count: Int)

/** How often something to avoid happened in one [period] ending today. */
class Occurrences(
    private val history: HabitHistory,
    val period: Period,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    calendar: HabitCalendar = HabitCalendar.GREGORIAN,
) {
    private val beginning = minOf(history.habit.createdOn, history.amounts.keys.minOrNull() ?: today)
    val from: LocalDate = period.days?.let { today.minusDays(it - 1) } ?: beginning
    val total: Int = count(from, today)

    /** In the period before. Null when the habit did not exist for all of it. */
    val before: Int? = period.days?.let { days ->
        val start = from.minusDays(days)
        if (beginning <= start) count(start, from.minusDays(1)) else null
    }
    val change: Int? = before?.let { total - it }

    val buckets = bucketsOf(period, from, today, firstDayOfWeek, calendar)

    /** One number per week or month. */
    val points: List<DatedCount> = generateSequence(buckets.first, buckets::next).takeWhile { it <= today }
        .map { DatedCount(it, count(it, buckets.next(it).minusDays(1))) }.toList()

    val weekdays: Map<DayOfWeek, Int> = DayOfWeek.entries.associateWith { day ->
        history.amounts.filterKeys { it in from..today && it.dayOfWeek == day }.values.sumOf { it.amount }.toInt()
    }

    /** For the trend, when its points are as long as the limit is for. */
    val maxPerPoint: Int? = history.habit.maxTimes.takeIf {
        history.hasLimit && history.habit.limitPeriod == if (buckets.areWeeks) LimitPeriod.WEEK else LimitPeriod.MONTH
    }

    /** Clean days are full, days with an occurrence are empty, and those within the limit are full with something missing. */
    val days: List<DatedShare> = dates(from, today).map {
        DatedShare(
            it,
            when (history.mark(it)) {
                DayMark.CLEAN -> Share(1, 1)
                DayMark.OCCURRED -> Share(0, 1)
                DayMark.ALLOWED -> Share(1, 1, 0.5)
                else -> Share(0, 0)
            },
        )
    }

    /** Whether anything happened that should not have. */
    val slipped: Boolean = days.any { it.share.done < it.share.due }

    private fun count(from: LocalDate, to: LocalDate) =
        history.amounts.filterKeys { it in from..to }.values.sumOf { it.amount }.toInt()
}

/** The place of a day in a chart with weeks as columns. */
data class GridCell(val column: Int, val row: Int)

fun gridCell(date: LocalDate, first: LocalDate, firstDayOfWeek: DayOfWeek): GridCell {
    val days = ChronoUnit.DAYS.between(first.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)), date).toInt()
    return GridCell(days / 7, days % 7)
}

/** The one that goes worst, when enough is known about at least two and they really differ. */
fun weakestWeekday(weekdays: Map<DayOfWeek, Share>): DayOfWeek? {
    val known = weekdays.mapNotNull { (day, share) -> share.reliablePercent?.let { day to it } }
    val weakest = known.minByOrNull { it.second } ?: return null
    return weakest.first.takeIf { known.maxOf { it.second } - weakest.second >= 10 }
}
