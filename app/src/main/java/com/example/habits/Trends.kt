package com.example.habits

import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * How many of the [due] habit days were [done].
 *
 * @param achieved like [done], but a partly finished day counts for the part that was reached
 */
data class Share(val done: Int, val due: Int, val achieved: Double = done.toDouble()) {
    val fraction: Double get() = if (due == 0) 0.0 else achieved / due

    /** Whether partly finished days raise the percentage above what [done] suggests. */
    val hasParts: Boolean get() = achieved > done + 0.001

    /** Null when nothing was due, which is not the same as 0%. */
    val percent: Int? get() = if (due == 0) null else (100 * fraction).roundToInt()

    operator fun plus(other: Share) = Share(done + other.done, due + other.due, achieved + other.achieved)

    /** Null as well when so few days are behind it that a percentage would mislead. */
    val reliablePercent: Int? get() = percent.takeIf { due >= MIN_DAYS }

    companion object {
        const val MIN_DAYS = 7
    }
}

data class DatedShare(val date: LocalDate, val share: Share)

data class Trend(val recent: Share, val before: Share) {
    /** In percentage points, matching the rounded percentages on screen. Null when either side is too short. */
    val change: Int? get() = recent.reliablePercent?.let { now -> before.reliablePercent?.let { now - it } }
}

/**
 * Counts scheduled days up to today. Days done without being scheduled count too, skipped days do not.
 * Habits to avoid are left out: they have no share to reach.
 * An open today is left out unless [countOpenToday], because it is not missed yet.
 *
 * @param countPeriods also counts what a finished week or month lacked of its number of times, on its last day.
 * Right for totals, but wrong for single days, because no single day was missed.
 */
fun share(
    histories: List<HabitHistory>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
    countOpenToday: Boolean = false,
    countPeriods: Boolean = false,
): Share {
    var done = 0
    var due = 0
    var achieved = 0.0
    var date = from
    while (date <= minOf(to, today)) {
        for (history in histories) {
            when (history.mark(date)) {
                DayMark.DONE -> { done++; due++; achieved++ }
                DayMark.OPEN -> if (date != today || countOpenToday) { due++; achieved += history.fraction(date) }
                DayMark.SKIPPED, DayMark.NOT_SCHEDULED, DayMark.CLEAN, DayMark.ALLOWED, DayMark.OCCURRED, DayMark.FREE -> Unit
            }
            if (countPeriods && date < today) due += history.missingOn(date)
        }
        date = date.plusDays(1)
    }
    return Share(done, due, achieved)
}

/**
 * One share per day since [first], for the week chart. Each is only worked out when it is asked for, because the chart
 * goes back to the first habit. Today shows the progress so far.
 */
class DayShares(val first: LocalDate, private val calculate: (LocalDate) -> Share) {
    constructor(histories: List<HabitHistory>, today: LocalDate) :
        this(firstDay(histories, today), { share(histories, it, it, today, countOpenToday = true) })

    // Filled in the background, and read while drawing.
    private val known = ConcurrentHashMap<LocalDate, Share>()

    operator fun get(date: LocalDate): Share = known.getOrPut(date) { calculate(date) }

    /** Seven days, oldest first. */
    fun week(last: LocalDate): List<DatedShare> = (6L downTo 0L).map { last.minusDays(it) }.map { DatedShare(it, get(it)) }
}
