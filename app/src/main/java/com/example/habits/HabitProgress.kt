package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** [OPEN] is a scheduled day without a completion: missed, or still to do if it is today. */
enum class DayMark { DONE, OPEN, NOT_SCHEDULED }

data class Streaks(val current: Int, val longest: Int)

/** Everything known about one habit. */
data class HabitHistory(val habit: Habit, val done: Set<LocalDate>, val pastSchedules: List<PastSchedule>) {
    private fun isScheduled(date: LocalDate): Boolean {
        val past = pastSchedules.filter { it.until >= date }.minByOrNull { it.until }
        return date.dayOfWeek in (past?.weekdays ?: habit.activeWeekdays)
    }

    /** Days before the habit existed count as not scheduled, unless they were marked done. */
    fun mark(date: LocalDate): DayMark = when {
        date in done -> DayMark.DONE
        date >= habit.createdOn && isScheduled(date) -> DayMark.OPEN
        else -> DayMark.NOT_SCHEDULED
    }

    /** Scheduled days done in a row. Today does not break the current streak while it is still open. */
    fun streaks(today: LocalDate): Streaks {
        var date = done.minOrNull() ?: return Streaks(0, 0)
        var current = 0
        var longest = 0
        while (date <= today) {
            if (isScheduled(date)) {
                if (date in done) current++ else if (date != today) current = 0
                longest = maxOf(longest, current)
            }
            date = date.plusDays(1)
        }
        return Streaks(current, longest)
    }
}

data class HabitRow(
    val id: Long,
    val name: String,
    /** Seven days, oldest first, ending today. */
    val week: List<DayMark>,
    val streak: Int,
) {
    val doneToday get() = week.last() == DayMark.DONE
}

/** The habits for [date], split by whether they are scheduled on that day. */
data class TodayState(
    val date: LocalDate,
    val scheduled: List<HabitRow>,
    val notScheduled: List<HabitRow>,
    val archived: List<HabitRow>,
    val lastDays: List<DatedShare>,
) {
    val doneCount get() = scheduled.count { it.doneToday }
    val isEmpty get() = scheduled.isEmpty() && notScheduled.isEmpty() && archived.isEmpty()
}

data class HabitsState(val date: LocalDate, val histories: List<HabitHistory>, val today: TodayState)

fun habitsState(
    habits: List<Habit>,
    completions: List<Completion>,
    pastSchedules: List<PastSchedule>,
    today: LocalDate,
): HabitsState {
    val doneDates = completions.groupBy({ it.habitId }, { it.date })
    val schedules = pastSchedules.groupBy { it.habitId }
    val histories = habits.map {
        HabitHistory(it, doneDates[it.id].orEmpty().toSet(), schedules[it.id].orEmpty())
    }
    return HabitsState(today, histories, todayState(histories, today))
}

private fun todayState(histories: List<HabitHistory>, today: LocalDate): TodayState {
    fun row(history: HabitHistory) = HabitRow(
        id = history.habit.id,
        name = history.habit.name,
        week = (6L downTo 0L).map { history.mark(today.minusDays(it)) },
        streak = history.streaks(today).current,
    )
    val (archived, active) = histories.partition { it.habit.archived }
    val (scheduled, notScheduled) = active.partition { today.dayOfWeek in it.habit.weekdays }
    return TodayState(
        date = today,
        scheduled = scheduled.map(::row),
        notScheduled = notScheduled.map(::row),
        archived = archived.map(::row),
        lastDays = lastSevenDays(histories, today),
    )
}

/** The weeks of a calendar page, with null for the cells outside the month. */
fun monthWeeks(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate?>> {
    val before = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDay.value, 7)
    val days = List<LocalDate?>(before) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    return days.chunked(7) { week -> week + List(7 - week.size) { null } }
}
