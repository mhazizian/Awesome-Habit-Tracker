package com.example.habits

import java.time.LocalDate

/** The piece of one habit in the star of a day. [fraction] is the part of its target that was reached. */
data class StarPiece(val color: HabitColor, val fraction: Double)

val List<StarPiece>.isWhole get() = isNotEmpty() && all { it.fraction >= 1 }

/**
 * One piece for each habit that counts on [date], in the user's own order, so the same ones as in the week chart.
 * Skipped habits and those to avoid have none.
 */
fun starPieces(histories: List<HabitHistory>, date: LocalDate): List<StarPiece> = histories.mapNotNull {
    when (it.mark(date)) {
        DayMark.DONE -> StarPiece(it.color, 1.0)
        DayMark.OPEN -> StarPiece(it.color, it.fraction(date))
        DayMark.SKIPPED, DayMark.NOT_SCHEDULED, DayMark.CLEAN, DayMark.ALLOWED, DayMark.OCCURRED, DayMark.FREE -> null
    }
}

/** How many points the star has. With few habits a piece has several, because it would not look like a star with fewer than five. */
fun starPoints(pieces: Int): Int = when (pieces) {
    0, 1, 2, 4 -> 8
    3 -> 6
    else -> pieces
}

/** @param kept whether nothing to avoid happened, or only within its limit. False while the day lasts, null without such a habit */
data class MosaicDay(val date: LocalDate, val pieces: List<StarPiece>, val kept: Boolean?)

/** @param days without those before the first habit and those still to come */
data class MosaicMonth(val start: LocalDate, val days: List<MosaicDay>) {
    val whole: Int = days.count { it.pieces.isWhole }

    /** Only drawn when there is something to avoid. */
    val hasFrame: Boolean = days.any { it.kept != null }
}

/** How many days had everything done in the month of [date], up to [today]. */
fun wholeDays(histories: List<HabitHistory>, date: LocalDate, today: LocalDate, calendar: HabitCalendar): Int =
    dates(calendar.monthStart(date), minOf(calendar.nextMonth(date).minusDays(1), today)).count { starPieces(histories, it).isWhole }

/** Every month since the first habit, the newest first. */
fun mosaicMonths(histories: List<HabitHistory>, today: LocalDate, calendar: HabitCalendar): List<MosaicMonth> {
    val first = firstDay(histories, today)
    return generateSequence(calendar.monthStart(today), calendar::previousMonth)
        .takeWhile { it >= calendar.monthStart(first) }
        .map { start ->
            val days = dates(maxOf(start, first), minOf(calendar.nextMonth(start).minusDays(1), today))
            MosaicMonth(start, days.map { MosaicDay(it, starPieces(histories, it), kept(histories, it, today)) })
        }
        .toList()
}

private fun kept(histories: List<HabitHistory>, date: LocalDate, today: LocalDate): Boolean? {
    val marks = histories.filter { it.avoid }.map { it.mark(date) }.filter { it != DayMark.NOT_SCHEDULED }
    return if (marks.isEmpty()) null else date < today && DayMark.OCCURRED !in marks
}
