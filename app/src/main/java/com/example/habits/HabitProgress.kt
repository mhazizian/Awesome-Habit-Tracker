package com.example.habits

import java.time.LocalDate

/** [OPEN] is a scheduled day without a completion: missed, or still to do if it is today. */
enum class DayMark { DONE, OPEN, NOT_SCHEDULED }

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
) {
    val doneCount get() = scheduled.count { it.doneToday }
}

fun todayState(habits: List<Habit>, completions: List<Completion>, today: LocalDate): TodayState {
    val doneDates = completions.groupBy({ it.habitId }, { it.date })
    val (scheduled, notScheduled) = habits.partition { today.dayOfWeek in it.weekdays }
    fun row(habit: Habit): HabitRow {
        val done = doneDates[habit.id].orEmpty().toSet()
        return HabitRow(
            id = habit.id,
            name = habit.name,
            week = (6L downTo 0L).map { dayMark(habit, done, today.minusDays(it)) },
            streak = streak(habit, done, today),
        )
    }
    return TodayState(today, scheduled.map(::row), notScheduled.map(::row))
}

/** Days before the habit existed count as not scheduled, unless they were marked done. */
fun dayMark(habit: Habit, done: Set<LocalDate>, date: LocalDate): DayMark = when {
    date in done -> DayMark.DONE
    date.dayOfWeek in habit.weekdays && date >= habit.createdOn -> DayMark.OPEN
    else -> DayMark.NOT_SCHEDULED
}

/** Scheduled days done in a row up to today. Today does not break the streak while it is still open. */
fun streak(habit: Habit, done: Set<LocalDate>, today: LocalDate): Int {
    val first = done.minOrNull() ?: return 0
    var count = 0
    var date = today
    while (date >= first) {
        if (date.dayOfWeek in habit.weekdays) {
            if (date in done) count++ else if (date != today) break
        }
        date = date.minusDays(1)
    }
    return count
}
