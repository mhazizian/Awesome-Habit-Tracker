package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** When the app has to wake up next, or null when there is nothing to remind of. */
fun nextMoment(reminders: List<Reminder>, summaryAt: LocalTime?, after: LocalDateTime): LocalDateTime? {
    val everyDay = DayOfWeek.entries.toSet()
    val times = reminders.map { it.time to it.weekdays } + listOfNotNull(summaryAt).map { it to everyDay }
    return times.mapNotNull { (time, weekdays) ->
        (0L..7L).map { after.toLocalDate().plusDays(it).atTime(time) }.find { it > after && it.dayOfWeek in weekdays }
    }.minOrNull()
}

/**
 * The day of the last moment from [from] to [to], or null when there was none that still matters:
 * the phone may have been off for days, or have delivered an alarm late.
 */
private fun lastDay(time: LocalTime, weekdays: Set<DayOfWeek>, from: LocalDateTime, to: LocalDateTime): LocalDate? =
    listOf(to.toLocalDate(), to.toLocalDate().minusDays(1)).find { day ->
        val moment = day.atTime(time)
        moment in from..to && day.dayOfWeek in weekdays && (day == to.toLocalDate() || moment > to.minusHours(1))
    }

/** Whether there is something left to do on [date]. Habits to avoid are always worth a reminder, but not in a pause. */
fun HabitHistory.needsReminder(date: LocalDate): Boolean = pauses.none { date in it } && when (mark(date)) {
    DayMark.OPEN -> true
    DayMark.FREE -> goal(date)?.reached == false // null when an interval is late, which was reminded of on its day
    DayMark.CLEAN, DayMark.ALLOWED, DayMark.OCCURRED -> true
    DayMark.DONE, DayMark.SKIPPED, DayMark.NOT_SCHEDULED -> false
}

/** The habits to remind of, with the day that the reminder is about. */
fun dueReminders(histories: List<HabitHistory>, from: LocalDateTime, to: LocalDateTime): List<Pair<HabitHistory, LocalDate>> =
    histories.filter { !it.habit.archived }.mapNotNull { history ->
        history.reminders.mapNotNull { lastDay(it.time, it.weekdays, from, to) }.maxOrNull()
            ?.takeIf(history::needsReminder)?.let { history to it }
    }

/** A reminder about [date] that the user wants to see again [at] a later moment. */
data class Snooze(val habitId: Long, val date: LocalDate, val at: LocalDateTime) {
    override fun toString() = "$habitId/$date/$at"

    companion object {
        fun parse(text: String): Snooze = text.split('/').let { (id, date, at) -> Snooze(id.toLong(), LocalDate.parse(date), LocalDateTime.parse(at)) }
    }
}

/** Those to show again now, unless the habit was finished in the meantime. Like other reminders, they may come an hour late past midnight. */
fun dueSnoozes(snoozes: Collection<Snooze>, histories: List<HabitHistory>, now: LocalDateTime): List<Pair<HabitHistory, LocalDate>> =
    snoozes.filter { it.at <= now && (it.date == now.toLocalDate() || it.at > now.minusHours(1)) }.mapNotNull { snooze ->
        histories.find { it.habit.id == snooze.habitId && !it.habit.archived && it.needsReminder(snooze.date) }?.let { it to snooze.date }
    }

/** What is left of the day, when the evening summary was due. Habits that fit any day of the week are not "left". */
fun summary(state: HabitsState, summaryAt: LocalTime?, from: LocalDateTime, to: LocalDateTime): Pair<LocalDate, List<HabitRow>>? {
    val day = summaryAt?.let { lastDay(it, DayOfWeek.entries.toSet(), from, to) } ?: return null
    return (day to state.on(day).scheduled.filter { it.mark == DayMark.OPEN }).takeIf { it.second.isNotEmpty() }
}
