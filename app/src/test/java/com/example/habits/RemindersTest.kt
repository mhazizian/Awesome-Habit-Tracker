package com.example.habits

import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemindersTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private val everyDay = DayOfWeek.entries.toSet()
    private val eight = LocalTime.of(8, 0)

    private fun at(time: String, day: LocalDate = wednesday): LocalDateTime = day.atTime(LocalTime.parse(time))

    private fun history(
        reminders: List<Reminder> = listOf(Reminder(1, eight)),
        done: Set<LocalDate> = emptySet(),
        skipped: Set<LocalDate> = emptySet(),
        habit: Habit = Habit(1, "Read", everyDay, wednesday.minusDays(30)),
    ) = HabitHistory(habit, done, emptyList(), skipped, reminders = reminders)

    private fun due(history: HabitHistory, from: String, to: String) =
        dueReminders(listOf(history), at(from), at(to)).map { it.second }

    @Test
    fun `the next moment is the first one that is still to come`() {
        val reminders = listOf(Reminder(1, eight), Reminder(1, LocalTime.of(12, 0), setOf(MONDAY)), Reminder(2, LocalTime.of(20, 0)))
        assertEquals(at("08:00"), nextMoment(reminders, null, at("07:59")))
        assertEquals(at("20:00"), nextMoment(reminders, null, at("08:00")))
        assertEquals(at("18:30"), nextMoment(reminders, LocalTime.of(18, 30), at("08:00")))
        assertEquals(at("08:00", wednesday.plusDays(1)), nextMoment(reminders, null, at("20:00")))
        assertNull(nextMoment(emptyList(), null, at("08:00")))
        // A week from now, because this one has just been.
        val weekly = listOf(Reminder(1, eight, setOf(WEDNESDAY)))
        assertEquals(at("08:00", wednesday.plusDays(7)), nextMoment(weekly, null, at("08:00")))
        assertEquals(LocalDate.of(2026, 12, 28).atTime(12, 0), nextMoment(reminders.drop(1).take(1), null, at("08:00")))
    }

    @Test
    fun `only habits with something left to do are reminded of`() {
        assertEquals(listOf(wednesday), due(history(), "08:00", "08:00"))
        assertEquals(emptyList<LocalDate>(), due(history(done = setOf(wednesday)), "08:00", "08:00"))
        assertEquals(emptyList<LocalDate>(), due(history(skipped = setOf(wednesday)), "08:00", "08:00"))
        assertEquals(emptyList<LocalDate>(), due(history(listOf(Reminder(1, eight, setOf(MONDAY)))), "08:00", "08:00"))
        val read = history().habit
        assertEquals(emptyList<LocalDate>(), due(history(habit = read.copy(archived = true)), "08:00", "08:00"))
        assertEquals(emptyList<LocalDate>(), due(history(habit = read.copy(weekdays = setOf(MONDAY))), "08:00", "08:00"))
        assertEquals(listOf(wednesday), due(history(habit = read.copy(type = HabitType.AVOID)), "08:00", "08:00"))
        // Twice a week: not on a day it was done, nor once it is reached.
        val twice = read.copy(pattern = Pattern(Rhythm.PER_WEEK, 2))
        assertEquals(listOf(wednesday), due(history(habit = twice, done = setOf(wednesday.minusDays(1))), "08:00", "08:00"))
        val reached = setOf(wednesday.minusDays(1), wednesday.minusDays(2))
        assertEquals(emptyList<LocalDate>(), due(history(habit = twice, done = reached), "08:00", "08:00"))
    }

    @Test
    fun `a late alarm still counts, but not one from days ago`() {
        assertEquals(listOf(wednesday), due(history(), "08:00", "13:00"))
        assertEquals(emptyList<LocalDate>(), due(history(), "08:01", "13:00"))
        val late = history(listOf(Reminder(1, LocalTime.of(23, 50))))
        val yesterday = wednesday.minusDays(1)
        fun shown(at: String, from: LocalDate = yesterday) = dueReminders(listOf(late), at("23:50", from), at(at)).map { it.second }
        assertEquals(listOf(yesterday), shown("00:20")) // about the day it was meant for
        assertEquals(emptyList<LocalDate>(), shown("09:00"))
        assertEquals(emptyList<LocalDate>(), shown("09:00", wednesday.minusDays(5)))
        // Several missed times give one reminder.
        assertEquals(1, due(history(listOf(Reminder(1, eight), Reminder(1, LocalTime.of(9, 0)))), "08:00", "13:00").size)
    }

    @Test
    fun `the evening summary lists what is left`() {
        val read = history().habit
        val state = HabitsState(
            wednesday,
            listOf(
                history(),
                history(done = setOf(wednesday), habit = read.copy(id = 2)),
                history(habit = read.copy(id = 3, type = HabitType.AVOID)),
                history(habit = read.copy(id = 4, pattern = Pattern(Rhythm.PER_WEEK, 2))),
            ),
        )
        val nine = LocalTime.of(21, 0)
        fun left(state: HabitsState, to: String) = summary(state, nine, at("08:00"), at(to))?.second?.map { it.id }
        assertEquals(listOf(1L), left(state, "21:00"))
        assertNull(left(state, "20:59"))
        assertNull(left(state.copy(histories = state.histories.drop(1)), "21:00"))
        assertNull(summary(state, null, at("08:00"), at("21:00")))
    }

    @Test
    fun `a snoozed reminder comes back unless the habit was finished`() {
        val snooze = Snooze(1, wednesday, at("09:00"))
        assertEquals(snooze, Snooze.parse(snooze.toString()))
        fun due(history: HabitHistory, now: LocalDateTime) = dueSnoozes(listOf(snooze), listOf(history), now).map { it.second }
        assertEquals(emptyList<LocalDate>(), due(history(), at("08:59")))
        assertEquals(listOf(wednesday), due(history(), at("09:00")))
        assertEquals(listOf(wednesday), due(history(), at("14:00"))) // the phone was off
        assertEquals(emptyList<LocalDate>(), due(history(done = setOf(wednesday)), at("09:00")))
        assertEquals(emptyList<LocalDate>(), due(history(), at("08:00", wednesday.plusDays(1))))
        // Snoozed past midnight, it is still about the day before.
        val late = Snooze(1, wednesday, at("00:20", wednesday.plusDays(1)))
        assertEquals(listOf(wednesday), dueSnoozes(listOf(late), listOf(history()), at("00:20", wednesday.plusDays(1))).map { it.second })
        assertEquals(0, dueSnoozes(listOf(snooze.copy(habitId = 9)), listOf(history()), at("09:00")).size) // deleted
    }
}
