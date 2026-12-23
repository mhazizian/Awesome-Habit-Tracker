package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** How many of the [due] habit days were [done]. */
data class Share(val done: Int, val due: Int) {
    /** Null when nothing was due, which is not the same as 0%. */
    val percent: Int? get() = if (due == 0) null else (100.0 * done / due).roundToInt()
}

data class DatedShare(val date: LocalDate, val share: Share)

data class Trend(val recent: Share, val before: Share) {
    /** In percentage points, matching the rounded percentages on screen. */
    val change: Int? get() = recent.percent?.let { now -> before.percent?.let { now - it } }
}

/**
 * Counts scheduled days up to today. Days done without being scheduled count too, skipped days do not.
 * An open today is left out unless [countOpenToday], because it is not missed yet.
 */
fun share(
    histories: List<HabitHistory>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
    countOpenToday: Boolean = false,
): Share {
    var done = 0
    var due = 0
    var date = from
    while (date <= minOf(to, today)) {
        for (history in histories) {
            when (history.mark(date)) {
                DayMark.DONE -> { done++; due++ }
                DayMark.OPEN -> if (date != today || countOpenToday) due++
                DayMark.SKIPPED, DayMark.NOT_SCHEDULED -> Unit
            }
        }
        date = date.plusDays(1)
    }
    return Share(done, due)
}

/** One share per day for seven days, oldest first. Today shows the progress so far. */
fun sevenDays(histories: List<HabitHistory>, today: LocalDate, until: LocalDate = today): List<DatedShare> =
    (6L downTo 0L).map { until.minusDays(it) }
        .map { DatedShare(it, share(histories, it, it, today, countOpenToday = true)) }

/** One share per calendar week, dated by its first day, oldest first, ending with the current week. */
fun weeklyShares(histories: List<HabitHistory>, today: LocalDate, firstDay: DayOfWeek, weeks: Int = 12): List<DatedShare> {
    val current = today.with(TemporalAdjusters.previousOrSame(firstDay))
    return (weeks - 1L downTo 0L).map { current.minusWeeks(it) }
        .map { DatedShare(it, share(histories, it, it.plusDays(6), today)) }
}

/** The last 28 days against the 28 before: whole weeks, so weekends weigh the same in both. */
fun trend(histories: List<HabitHistory>, today: LocalDate) = Trend(
    recent = share(histories, today.minusDays(27), today, today),
    before = share(histories, today.minusDays(55), today.minusDays(28), today),
)
