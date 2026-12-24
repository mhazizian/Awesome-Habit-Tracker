package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LimitTest {
    private val wednesday = LocalDate.of(2026, 12, 23)

    /** @param times how often it happened, by day of December */
    private fun history(period: LimitPeriod, max: Int, times: Map<Int, Int>, start: LocalDate = LocalDate.of(2026, 11, 30)) = habitsState(
        listOf(Habit(1, "Coffee", DayOfWeek.entries.toSet(), start, type = HabitType.AVOID, maxTimes = max, limitPeriod = period)),
        times.map { (day, count) -> Completion(1, LocalDate.of(2026, 12, day), count.toDouble()) },
        emptyList(),
        emptyList(),
        wednesday,
        weekStart = DayOfWeek.MONDAY,
    ).histories.single()

    private fun HabitHistory.markOn(day: Int) = mark(LocalDate.of(2026, 12, day))

    @Test
    fun `days turn red only from the one that goes over the limit`() {
        val history = history(LimitPeriod.WEEK, 2, mapOf(14 to 1, 16 to 1, 18 to 1, 21 to 2))
        assertEquals(listOf(DayMark.ALLOWED, DayMark.CLEAN, DayMark.ALLOWED, DayMark.CLEAN, DayMark.OCCURRED, DayMark.CLEAN), (14..19).map { history.markOn(it) })
        assertEquals(DayMark.ALLOWED, history.markOn(21))
        assertEquals(Limit(3, 2, LimitPeriod.WEEK), history.limit(LocalDate.of(2026, 12, 20)))
        assertEquals(Limit(2, 2, LimitPeriod.WEEK), history.limit(wednesday)) // a new week
        assertEquals(DayMark.OCCURRED, history(LimitPeriod.WEEK, 0, mapOf(14 to 1)).markOn(14))
        assertNull(history(LimitPeriod.WEEK, 0, mapOf(14 to 1)).limit(wednesday))
    }

    @Test
    fun `the streak counts whole weeks within the limit`() {
        // Weeks of 30 November, 7 and 14 December are over, and the current one is still open.
        assertEquals(Streaks(3, 3), history(LimitPeriod.WEEK, 2, mapOf(1 to 2, 14 to 1)).streaks(wednesday))
        assertEquals(Streaks(1, 1), history(LimitPeriod.WEEK, 2, mapOf(8 to 3)).streaks(wednesday))
        // Over it already.
        assertEquals(Streaks(0, 3), history(LimitPeriod.WEEK, 2, mapOf(22 to 3)).streaks(wednesday))
        // The first week was not whole.
        assertEquals(Streaks(2, 2), history(LimitPeriod.WEEK, 2, emptyMap(), start = LocalDate.of(2026, 12, 2)).streaks(wednesday))
        assertEquals(StreakUnit.WEEKS, history(LimitPeriod.WEEK, 2, emptyMap()).streakUnit)
        // As it stood last week.
        assertEquals(2, history(LimitPeriod.WEEK, 2, emptyMap()).streaks(wednesday, until = LocalDate.of(2026, 12, 16)).current)
    }

    @Test
    fun `days and months have limits too`() {
        val daily = history(LimitPeriod.DAY, 1, mapOf(20 to 2, 21 to 1))
        assertEquals(DayMark.OCCURRED, daily.markOn(20))
        assertEquals(DayMark.ALLOWED, daily.markOn(21))
        assertEquals(Streaks(2, 20), daily.streaks(wednesday))
        val monthly = history(LimitPeriod.MONTH, 3, mapOf(1 to 2, 20 to 2), start = LocalDate.of(2026, 10, 1))
        assertEquals(DayMark.ALLOWED, monthly.markOn(1))
        assertEquals(DayMark.OCCURRED, monthly.markOn(20))
        assertEquals(Streaks(0, 2), monthly.streaks(wednesday))
    }

    @Test
    fun `only going over the limit is answered like a slip`() {
        fun row(count: Int) = habitsState(
            listOf(Habit(1, "Coffee", DayOfWeek.entries.toSet(), wednesday, type = HabitType.AVOID, maxTimes = 1)),
            if (count == 0) emptyList() else listOf(Completion(1, wednesday, count.toDouble())),
            emptyList(),
            emptyList(),
            wednesday,
        ).today.scheduled.single()
        assertEquals(Reaction.STEP, reaction(row(0), row(1)))
        assertEquals(Reaction.SLIP, reaction(row(1), row(2)))
        assertEquals(Reaction.SLIP, reaction(row(2), row(3)))
        assertEquals(Reaction.NONE, reaction(row(3), row(2)))
    }

    @Test
    fun `statistics tell days within the limit from slips`() {
        val history = history(LimitPeriod.WEEK, 2, mapOf(14 to 1, 21 to 3))
        val occurrences = Occurrences(history, Period.MONTHS_3, wednesday, DayOfWeek.MONDAY)
        assertEquals(true, occurrences.slipped)
        assertEquals(2, occurrences.maxPerPoint)
        assertNull(Occurrences(history, Period.YEAR, wednesday, DayOfWeek.MONDAY).maxPerPoint) // months
        assertEquals(false, Occurrences(history(LimitPeriod.WEEK, 2, mapOf(14 to 1)), Period.MONTHS_3, wednesday, DayOfWeek.MONDAY).slipped)
    }
}
