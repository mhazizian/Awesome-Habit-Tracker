package com.example.habits

import androidx.room3.ColumnInfo
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The stored names are permanent. */
enum class Rhythm {
    /** On certain days of the week. */
    WEEKDAYS,

    /** Every [Pattern.times] days. */
    INTERVAL,

    /** On certain days of the month. */
    MONTH_DAYS,

    /** [Pattern.times] times a week, on any day. */
    PER_WEEK,

    /** [Pattern.times] times a month, on any day. */
    PER_MONTH,
}

/** Everything about a schedule but the days of the week, which are older and have their own column. */
data class Pattern(
    @ColumnInfo(defaultValue = "WEEKDAYS") val rhythm: Rhythm = Rhythm.WEEKDAYS,
    @ColumnInfo(defaultValue = "1") val times: Int = 1,
    /** From 1 to 31. In a shorter month, the days it does not have fall on its last one. */
    @ColumnInfo(defaultValue = "0") val monthDays: Set<Int> = emptySet(),
    /** The one that [monthDays] were chosen in. It stays, so that changing the setting does not move them. */
    @ColumnInfo(defaultValue = "GREGORIAN") val calendar: HabitCalendar = HabitCalendar.GREGORIAN,
    /** The first day of an interval, or null for the start date of the habit. Later ones are counted from the last time it was done. */
    val anchor: LocalDate? = null,
    /** The last day, or null when the habit goes on. */
    val endsOn: LocalDate? = null,
)

/** @param weekdays only means something for [Rhythm.WEEKDAYS] */
data class Schedule(val weekdays: Set<DayOfWeek>, val pattern: Pattern = Pattern()) {
    /** Any day will do, so that no single day can be missed. */
    val flexible get() = pattern.rhythm == Rhythm.PER_WEEK || pattern.rhythm == Rhythm.PER_MONTH

    /**
     * @param start the start date of the habit
     * @param lastDone the last day before [date] on which it was done
     */
    fun includes(date: LocalDate, start: LocalDate, lastDone: LocalDate?): Boolean = with(pattern) {
        if (endsOn != null && date > endsOn) return false
        when (rhythm) {
            Rhythm.WEEKDAYS -> date.dayOfWeek in weekdays
            Rhythm.INTERVAL -> daysInto(date, start, lastDone) == 0L
            Rhythm.MONTH_DAYS -> {
                val day = calendar.dayOfMonth(date)
                day in monthDays || calendar.dayOfMonth(date.plusDays(1)) == 1 && monthDays.any { it > day }
            }
            Rhythm.PER_WEEK, Rhythm.PER_MONTH -> true
        }
    }

    /** Days since the interval was last due, if nothing was done since. What was done before its first day does not move it. */
    fun daysInto(date: LocalDate, start: LocalDate, lastDone: LocalDate?): Long {
        val first = pattern.anchor ?: start
        val from = lastDone?.takeIf { it >= first || date < first } ?: first
        return Math.floorMod(ChronoUnit.DAYS.between(from, date), pattern.times.toLong())
    }

    /** With the first day of an interval written down, so that a new start date does not move it. */
    fun fixed(start: LocalDate) =
        if (pattern.rhythm == Rhythm.INTERVAL && pattern.anchor == null) copy(pattern = pattern.copy(anchor = start)) else this

    /** Whether nothing but the end differs. */
    fun sameDays(other: Schedule) =
        weekdays == other.weekdays && pattern.copy(endsOn = null) == other.pattern.copy(endsOn = null)

    companion object {
        /** For the time a habit is archived. */
        val NEVER = Schedule(emptySet())
    }
}

/** How often a flexible habit was done in the week or month of a day, of the number wanted. */
data class Goal(val done: Int, val target: Int, val unit: StreakUnit) {
    val reached get() = done >= target
}

/** What the length of a streak is counted in. Days are scheduled ones. */
enum class StreakUnit { DAYS, WEEKS, MONTHS }

val Rhythm.streakUnit get() = when (this) {
    Rhythm.PER_WEEK -> StreakUnit.WEEKS
    Rhythm.PER_MONTH -> StreakUnit.MONTHS
    else -> StreakUnit.DAYS
}
