package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** [OPEN] is a scheduled day without a completion: missed, or still to do if it is today. [SKIPPED] days count as neither. */
enum class DayMark { DONE, OPEN, SKIPPED, NOT_SCHEDULED }

data class Streaks(val current: Int, val longest: Int)

/** Everything known about one habit. */
data class HabitHistory(
    val habit: Habit,
    val done: Set<LocalDate>,
    val pastSchedules: List<PastSchedule>,
    val skipped: Set<LocalDate> = emptySet(),
) {
    private fun isScheduled(date: LocalDate): Boolean {
        val past = pastSchedules.filter { it.until >= date }.minByOrNull { it.until }
        return date.dayOfWeek in (past?.weekdays ?: habit.activeWeekdays)
    }

    /** Whether the habit is expected on [date]: scheduled, and not before the start date. */
    fun isDue(date: LocalDate): Boolean = date >= habit.createdOn && isScheduled(date)

    /** Days before the start date count as not scheduled, unless they were marked done. */
    fun mark(date: LocalDate): DayMark = when {
        date in done -> DayMark.DONE
        !isDue(date) -> DayMark.NOT_SCHEDULED
        date in skipped -> DayMark.SKIPPED
        else -> DayMark.OPEN
    }

    /**
     * Scheduled days done in a row, as they stood on [until]. Skipped days neither break nor add to a streak,
     * and today does not break the current one while it is still open.
     */
    fun streaks(today: LocalDate, until: LocalDate = today): Streaks {
        val runs = runs(today, until)
        return Streaks(runs.find { it.ongoing }?.length ?: 0, runs.maxOfOrNull { it.length } ?: 0)
    }

    /** All streaks up to [until], oldest first. */
    fun runs(today: LocalDate, until: LocalDate = today): List<Run> {
        val first = done.minOrNull()?.takeIf { it <= until } ?: return emptyList()
        return runs(
            dates(first, until).map { date ->
                date to when {
                    !isScheduled(date) -> null
                    date in done -> true
                    date == today || date in skipped -> null
                    else -> false
                }
            },
        )
    }
}

data class HabitRow(
    val id: Long,
    val name: String,
    /** Seven days, oldest first, ending with the day on screen. */
    val week: List<DayMark>,
    /** As it stood at the end of the day on screen. */
    val streak: Int,
) {
    val mark get() = week.last()
    val done get() = mark == DayMark.DONE
    val entry get() = when (mark) {
        DayMark.DONE -> DayEntry.DONE
        DayMark.SKIPPED -> DayEntry.SKIPPED
        else -> null
    }
}

/** The habits for [date], which is [today] or an earlier day, split by whether they are scheduled on that day. */
data class DayState(
    val date: LocalDate,
    val today: LocalDate,
    val scheduled: List<HabitRow>,
    val notScheduled: List<HabitRow>,
    val archived: List<HabitRow>,
    /** Seven days including [date]: the last seven, or an earlier block of seven. */
    val squares: List<DatedShare>,
) {
    val doneCount get() = scheduled.count { it.done }

    /** Skipped habits are neither done nor left to do. */
    val dueCount get() = scheduled.count { it.mark != DayMark.SKIPPED }
    val isEmpty get() = scheduled.isEmpty() && notScheduled.isEmpty() && archived.isEmpty()
}

/** [date] is today. The histories are in the user's own order. */
data class HabitsState(val date: LocalDate, val histories: List<HabitHistory>) {
    val today by lazy { on(date) }

    fun on(day: LocalDate): DayState {
        fun row(history: HabitHistory) = HabitRow(
            id = history.habit.id,
            name = history.habit.name,
            week = (6L downTo 0L).map { history.mark(day.minusDays(it)) },
            streak = history.streaks(date, until = day).current,
        )
        val (archived, active) = histories.partition { it.habit.archived }
        val (scheduled, notScheduled) = active.partition { it.isDue(day) }
        val daysAgo = ChronoUnit.DAYS.between(day, date)
        return DayState(
            date = day,
            today = date,
            scheduled = scheduled.map(::row),
            notScheduled = notScheduled.map(::row),
            archived = archived.map(::row),
            squares = sevenDays(histories, date, until = date.minusDays(daysAgo / 7 * 7)),
        )
    }
}

fun habitsState(
    habits: List<Habit>,
    completions: List<Completion>,
    pastSchedules: List<PastSchedule>,
    skips: List<Skip>,
    today: LocalDate,
): HabitsState {
    val doneDates = completions.groupBy({ it.habitId }, { it.date })
    val skippedDates = skips.groupBy({ it.habitId }, { it.date })
    val schedules = pastSchedules.groupBy { it.habitId }
    return HabitsState(
        today,
        habits.map {
            HabitHistory(
                it,
                doneDates[it.id].orEmpty().toSet(),
                schedules[it.id].orEmpty(),
                skippedDates[it.id].orEmpty().toSet(),
            )
        },
    )
}

/** The weeks of a calendar page, with null for the cells outside the month. */
fun monthWeeks(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate?>> {
    val before = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDay.value, 7)
    val days = List<LocalDate?>(before) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    return days.chunked(7) { week -> week + List(7 - week.size) { null } }
}
