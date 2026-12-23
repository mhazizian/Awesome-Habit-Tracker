package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PausesAndGoalsTest {
    private val everyDay = DayOfWeek.entries.toSet()
    private val today = day(23)
    private val read = Habit(1, "Read", everyDay, LocalDate.of(2026, 11, 1))

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun days(vararg numbers: Int) = numbers.map(::day).toSet()

    @Test
    fun `a pause breaks no streak and counts nowhere`() {
        val history = HabitHistory(read, days(14, 15, 21, 22), emptyList(), pauses = listOf(Pause(day(16), day(20))))
        assertEquals(4, history.streaks(today).current)
        assertEquals(2, history.copy(pauses = listOf(Pause(day(16), day(19)))).streaks(today).current)
        assertEquals(Share(4, 4), share(listOf(history), day(14), day(22), today))
        assertEquals(DayMark.NOT_SCHEDULED, history.mark(day(16)))
        assertTrue(history.isDueButPaused(day(16)))
        assertFalse(history.isDueButPaused(day(21)))
        // Done on a holiday all the same.
        assertEquals(DayMark.DONE, history.copy(done = days(17)).mark(day(17)))
    }

    @Test
    fun `a pause without an end goes on, and only habits to avoid stay`() {
        val pause = listOf(Pause(day(20)))
        val avoid = read.copy(id = 2, type = HabitType.AVOID)
        val state = habitsState(listOf(read, avoid), emptyList(), emptyList(), emptyList(), today, pauses = pause).today
        assertEquals(listOf(2L), state.scheduled.map { it.id })
        assertEquals(listOf(1L), state.notScheduled.map { it.id })
        assertEquals(pause.single(), state.pause)
        val reminders = listOf(Reminder(1, LocalTime.of(8, 0)))
        for (habit in listOf(read, avoid)) {
            val history = HabitHistory(habit, emptySet(), emptyList(), reminders = reminders, pauses = pause)
            assertFalse(history.needsReminder(today))
            assertTrue(history.needsReminder(day(19)))
        }
    }

    @Test
    fun `a week with a pause cannot be missed`() {
        val twice = read.copy(pattern = Pattern(Rhythm.PER_WEEK, 2))
        // Weeks from Monday: 7, 14 and 21 December.
        val history = HabitHistory(twice, days(7, 8, 14, 21, 22), emptyList())
        assertEquals(1, history.streaks(today).current)
        assertEquals(1, history.missingOn(day(20)))
        val paused = history.copy(pauses = listOf(Pause(day(18), day(19))))
        assertEquals(2, paused.streaks(today).current)
        assertEquals(0, paused.missingOn(day(20)))
    }

    @Test
    fun `a goal counts days, or adds up amounts`() {
        val monthly = read.copy(goal = 20.0)
        val history = HabitHistory(monthly, days(1, 2, 22) + LocalDate.of(2026, 11, 30), emptyList())
        assertEquals(GoalProgress(3.0, 20.0, GoalPeriod.MONTH, 8), history.goalProgress(today))
        assertEquals(2.0, history.goalProgress(day(2))!!.reached, 0.0)
        // 1 Dey 1405 is 22 December 2026, and the year began on 21 March.
        assertEquals(GoalProgress(1.0, 20.0, GoalPeriod.MONTH, 28), history.copy(calendar = HabitCalendar.JALALI).goalProgress(today))
        val yearly = history.copy(habit = monthly.copy(goalPeriod = GoalPeriod.YEAR), calendar = HabitCalendar.JALALI)
        assertEquals(GoalProgress(4.0, 20.0, GoalPeriod.YEAR, 87), yearly.goalProgress(today))
        val hours = HabitHistory(
            read.copy(type = HabitType.AMOUNT, unit = "hours", goal = 10.0, goalPeriod = GoalPeriod.WEEK),
            emptySet(),
            emptyList(),
            amounts = mapOf(day(18) to DayEntry.Amount(9.0), day(19) to DayEntry.Amount(1.5, 2.0), day(23) to DayEntry.Amount(9.0)),
            weekStart = DayOfWeek.SATURDAY,
        )
        assertEquals(GoalProgress(10.5, 10.0, GoalPeriod.WEEK, 2), hours.goalProgress(today))
        assertNull(HabitHistory(read, emptySet(), emptyList()).goalProgress(today))
    }

    @Test
    fun `the timer keeps its time over breaks and stops at its length`() {
        val timer = HabitTimer(1, today, "Study", "Minutes", length = 60_000, collected = 20_000, since = 1_000_000)
        assertEquals(30_000, timer.elapsed(1_010_000))
        assertEquals(30_000, timer.shown(1_010_000))
        assertEquals(20_000, timer.elapsed(900_000)) // the clock was set back
        assertFalse(timer.isOver(1_039_999))
        assertTrue(timer.isOver(1_040_000))
        assertEquals(1.0, timer.amount(9_000_000), 0.0)
        assertEquals(20_000, timer.copy(since = null).elapsed(9_000_000))
    }

    @Test
    fun `units of time are recognised in both languages`() {
        assertEquals(listOf(TimeUnit.MINUTES, TimeUnit.HOURS, TimeUnit.MINUTES, TimeUnit.HOURS, null, null), listOf(" Min. ", "hours", "دقیقه", "ساعت", "m", "").map(TimeUnit::of))
        assertEquals(1.5, TimeUnit.HOURS.amount(5_400_000), 0.0)
        assertEquals(0.7, TimeUnit.MINUTES.amount(40_000), 0.0)
        assertEquals("0:01", clockText(400, countdown = true, Locale.ENGLISH))
        assertEquals("0:00", clockText(400, countdown = false, Locale.ENGLISH))
        assertEquals("1:01:05", clockText(3_665_000, countdown = false, Locale.ENGLISH))
    }
}
