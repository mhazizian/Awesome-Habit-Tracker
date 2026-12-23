package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/** Whole weeks, so that every weekday weighs the same. */
enum class Period(val days: Long?) { WEEKS_4(28), MONTHS_3(91), YEAR(364), ALL(null) }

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

/**
 * What happened after missing a habit.
 * @param misses how many times it was missed at least once
 * @param nextTime how often it was then done at the very next scheduled time
 * @param averageLength scheduled days missed in a row, on average
 */
data class Recovery(val misses: Int, val nextTime: Int, val averageLength: Double?)

/**
 * The lengths of the misses in a row that began on [from] or later. A single miss that is not followed by
 * anything yet is left out, because the next scheduled time is still to come.
 */
private fun missLengths(history: HabitHistory, from: LocalDate, today: LocalDate): List<Int> {
    val lengths = mutableListOf<Int>()
    var length = 0
    for (date in dates(from, today)) {
        when (history.mark(date)) {
            DayMark.OPEN -> if (date != today) length++
            DayMark.DONE -> {
                if (length > 0) lengths += length
                length = 0
            }
            DayMark.SKIPPED, DayMark.NOT_SCHEDULED, DayMark.CLEAN, DayMark.OCCURRED, DayMark.FREE -> Unit
        }
    }
    if (length > 1) lengths += length
    return lengths
}

fun recovery(histories: List<HabitHistory>, from: LocalDate, today: LocalDate): Recovery {
    val lengths = histories.flatMap { missLengths(it, from, today) }
    return Recovery(lengths.size, lengths.count { it == 1 }, if (lengths.isEmpty()) null else lengths.average())
}

/** The first day on which anything was due or done. */
fun firstDay(histories: List<HabitHistory>, today: LocalDate): LocalDate =
    minOf(today, histories.minOfOrNull { minOf(it.habit.createdOn, it.done.minOrNull() ?: today) } ?: today)

data class HabitTrend(val habit: Habit, val trend: Trend, val color: HabitColor = HabitColor.SAFFRON)

/** Everything the statistics show about [histories] in one [period] ending today. */
class Statistics(
    histories: List<HabitHistory>,
    val period: Period,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    calendar: HabitCalendar = HabitCalendar.GREGORIAN,
) {
    val from: LocalDate = period.days?.let { today.minusDays(it - 1) } ?: firstDay(histories, today)

    private val firstWeek: LocalDate = from.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    private val firstMonth: LocalDate = minOf(calendar.monthStart(from), calendar.previousMonth(today))

    /** Whole months, so it starts before the period. An open today is left out. */
    private val allDays: List<DatedShare> = shares(histories, today, countPeriods = false)

    /** With what whole weeks and months lacked, for totals. The same list when no habit has such a number. */
    private val allTotals: List<DatedShare> =
        if (histories.any { history -> history.flexible || history.pastSchedules.any { it.schedule.flexible } }) {
            shares(histories, today, countPeriods = true)
        } else {
            allDays
        }

    private fun shares(histories: List<HabitHistory>, today: LocalDate, countPeriods: Boolean) =
        dates(minOf(firstWeek, firstMonth), today)
            .map { DatedShare(it, share(histories, it, it, today, countPeriods = countPeriods)) }

    /** One share per day of the period. Today shows the progress so far. */
    val days: List<DatedShare> = allDays.filter { it.date >= from && it.date != today } +
        DatedShare(today, share(histories, today, today, today, countOpenToday = true))

    /** Against the period of the same length before it, which "everything" does not have. */
    val trend: Trend = trendOf(histories, today)

    /** Whole calendar weeks. Null for long periods, whose months say more. */
    val weeks: List<DatedShare>? = if (period == Period.WEEKS_4 || period == Period.MONTHS_3) {
        allTotals.filter { it.date >= firstWeek }
            .groupBy { it.date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)) }
            .map { (week, days) -> DatedShare(week, days.total()) }
    } else {
        null
    }

    /** Whole calendar months, at least this one and the last. */
    val months: List<DatedShare> = allTotals.filter { it.date >= firstMonth }
        .groupBy { calendar.monthStart(it.date) }
        .map { (month, days) -> DatedShare(month, days.total()) }

    val weekdays: Map<DayOfWeek, Share> = allDays.filter { it.date >= from }
        .groupBy { it.date.dayOfWeek }
        .mapValues { (_, days) -> days.total() }

    /** Days on which everything scheduled was done. */
    val perfectDays: Int = days.count { it.isPerfect }

    /** Days on which anything was scheduled; today only once it is perfect. */
    val countedDays: Int = days.count { it.share.due > 0 && (it.date != today || it.isPerfect) }

    val longestPerfectRun: Run? = runs(
        days.map { it.date to if (it.share.due == 0 || it.date == today && !it.isPerfect) null else it.isPerfect },
    ).maxByOrNull { it.length }

    /** Runs that reached into the period, with their real beginning. Only meaningful for one habit. */
    val runs: List<Run> = histories.singleOrNull()?.runs(today).orEmpty().filter { it.end >= from }

    val recovery: Recovery = recovery(histories, from, today)

    /** Active habits, the best first. Without enough days a habit comes last. Those to avoid have no share. */
    val byHabit: List<HabitTrend> = histories.filterNot { it.habit.archived || it.avoid }
        .map { HabitTrend(it.habit, trendOf(listOf(it), today), it.color) }
        .sortedByDescending { it.trend.recent.reliablePercent ?: -1 }

    val improved: List<HabitTrend> = byHabit.filter { (it.trend.change ?: 0) > 0 }
        .sortedByDescending { it.trend.change }.take(3)
    val worsened: List<HabitTrend> = byHabit.filter { (it.trend.change ?: 0) < 0 }
        .sortedBy { it.trend.change }.take(3)

    /** Every category with its archived habits, and "" for the habits without one. Empty when none is used. */
    val byCategory: List<Pair<String, Trend>> = histories.filterNot { it.avoid }
        .groupBy { it.habit.category }
        .takeIf { groups -> groups.keys.any { it.isNotEmpty() } }.orEmpty()
        .map { (category, group) -> category to trendOf(group, today) }
        .sortedByDescending { (_, trend) -> trend.recent.reliablePercent ?: -1 }

    private fun trendOf(histories: List<HabitHistory>, today: LocalDate) = Trend(
        recent = share(histories, from, today, today, countPeriods = true),
        before = period.days?.let { share(histories, from.minusDays(it), from.minusDays(1), today, countPeriods = true) } ?: Share(0, 0),
    )
}

private val DatedShare.isPerfect get() = share.due > 0 && share.done == share.due

private fun List<DatedShare>.total() = fold(Share(0, 0)) { sum, day -> sum + day.share }

/** How much of a habit with a count or an amount was done from [from] to [today]. */
class AmountTotals(history: HabitHistory, from: LocalDate, today: LocalDate) {
    private val recorded = history.amounts.filterKeys { it in from..today }
    val total: Double = recorded.values.sumOf { it.amount }
    val best: Pair<LocalDate, Double>? = recorded.maxByOrNull { it.value.amount }?.let { it.key to it.value.amount }

    /**
     * Days it was due, or done without being due. Today only counts once the target is reached.
     * With a number of times a week or month: days with an entry.
     */
    private val days: List<LocalDate> = dates(from, today).filter {
        when (history.mark(it)) {
            DayMark.DONE -> true
            DayMark.OPEN -> it != today
            DayMark.FREE -> it != today && history.amount(it) > 0
            else -> false
        }
    }

    /** Per scheduled day, null when there are too few of them. */
    val average: Double? = if (days.size < Share.MIN_DAYS) null else days.sumOf { history.amount(it) } / days.size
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

    /** Null when it never happened. */
    val daysSinceLast: Int? = history.amounts.filter { it.key <= today && it.value.amount > 0 }.keys.maxOrNull()
        ?.let { ChronoUnit.DAYS.between(it, today).toInt() }

    val weeks: List<DatedCount>? = if (period == Period.WEEKS_4 || period == Period.MONTHS_3) {
        val first = from.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        generateSequence(first) { it.plusWeeks(1) }.takeWhile { it <= today }
            .map { DatedCount(it, count(it, it.plusDays(6))) }.toList()
    } else {
        null
    }

    val months: List<DatedCount> =
        generateSequence(minOf(calendar.monthStart(from), calendar.previousMonth(today)), calendar::nextMonth)
            .takeWhile { it <= today }
            .map { DatedCount(it, count(it, calendar.nextMonth(it).minusDays(1))) }.toList()

    val weekdays: Map<DayOfWeek, Int> = DayOfWeek.entries.associateWith { day ->
        history.amounts.filterKeys { it in from..today && it.dayOfWeek == day }.values.sumOf { it.amount }.toInt()
    }

    /** Clean days are full, days with an occurrence are empty, as everywhere else in the app. */
    val days: List<DatedShare> = dates(from, today).map {
        DatedShare(
            it,
            when (history.mark(it)) {
                DayMark.CLEAN -> Share(1, 1)
                DayMark.OCCURRED -> Share(0, 1)
                else -> Share(0, 0)
            },
        )
    }

    /** The times without it that reached into the period. */
    val runs: List<Run> = history.runs(today).filter { it.end >= from }

    private fun count(from: LocalDate, to: LocalDate) =
        history.amounts.filterKeys { it in from..to }.values.sumOf { it.amount }.toInt()
}

/** The place of a day in a chart with weeks as columns. */
data class GridCell(val column: Int, val row: Int)

fun gridCell(date: LocalDate, first: LocalDate, firstDayOfWeek: DayOfWeek): GridCell {
    val days = ChronoUnit.DAYS.between(first.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)), date).toInt()
    return GridCell(days / 7, days % 7)
}

/** The best and the weakest weekday, when enough is known about both and they really differ. */
fun extremeWeekdays(weekdays: Map<DayOfWeek, Share>): Pair<DayOfWeek, DayOfWeek>? {
    val known = weekdays.mapNotNull { (day, share) -> share.reliablePercent?.let { day to it } }
    val best = known.maxByOrNull { it.second } ?: return null
    val weakest = known.minBy { it.second }
    return if (abs(best.second - weakest.second) < 10) null else best.first to weakest.first
}
