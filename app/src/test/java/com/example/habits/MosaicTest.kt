package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MosaicTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val everyDay = DayOfWeek.entries.toSet()

    private fun history(
        done: Iterable<Long> = emptyList(), age: Long = 40, type: HabitType = HabitType.ONCE, amounts: Map<Long, Double> = emptyMap(),
        skipped: Set<Long> = emptySet(), color: HabitColor = HabitColor.SAFFRON, pattern: Pattern = Pattern(), pauses: List<Pause> = emptyList(),
    ) = HabitHistory(
        Habit(name = "Read", weekdays = everyDay, createdOn = today.minusDays(age), type = type, target = if (amounts.isEmpty()) 1.0 else 8.0, pattern = pattern),
        done.map(today::minusDays).toSet(),
        emptyList(),
        skipped.map(today::minusDays).toSet(),
        amounts.entries.associate { (ago, amount) -> today.minusDays(ago) to DayEntry.Amount(amount, if (type == HabitType.AVOID) 1.0 else 8.0) },
        color,
        pauses = pauses,
    )

    @Test
    fun `a day has one piece for each habit that counts`() {
        val histories = listOf(
            history(listOf(0), color = HabitColor.GREEN),
            history(type = HabitType.COUNT, amounts = mapOf(0L to 6.0), color = HabitColor.BLUE),
            history(),
            history(skipped = setOf(0)),
            history(type = HabitType.AVOID),
            history(pattern = Pattern(Rhythm.PER_WEEK, 3)),
        )
        val pieces = starPieces(histories, today)
        assertEquals(listOf(StarPiece(HabitColor.GREEN, 1.0), StarPiece(HabitColor.BLUE, 0.75), StarPiece(HabitColor.SAFFRON, 0.0)), pieces)
        assertEquals(sevenDays(histories, today).last().share.due, pieces.size)
        assertFalse(pieces.isWhole)
        assertTrue(pieces.take(1).isWhole)
        assertFalse(emptyList<StarPiece>().isWhole)
    }

    @Test
    fun `a number of times a week adds a piece only when done`() {
        assertEquals(1, starPieces(listOf(history(listOf(0), pattern = Pattern(Rhythm.PER_WEEK, 3))), today).size)
    }

    @Test
    fun `every piece has the same number of points`() {
        for (pieces in 1..40) {
            assertEquals(0, starPoints(pieces) % pieces)
            assertTrue(starPoints(pieces) >= 5)
        }
        assertEquals(listOf(5, 8, 13), listOf(5, 8, 13).map(::starPoints))
    }

    @Test
    fun `months begin with the first habit and end today`() {
        val months = mosaicMonths(listOf(history(0L..2L)), today, HabitCalendar.GREGORIAN)
        assertEquals(listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1)), months.map { it.start })
        assertEquals(listOf(26, 15), months.map { it.days.size }) // since 16 November
        assertEquals(listOf(3, 0), months.map { it.whole })
        assertFalse(months.first().hasFrame)
        // 1 Dey began on 22 December.
        assertEquals(LocalDate.of(2026, 12, 22), mosaicMonths(listOf(history()), today, HabitCalendar.JALALI).first().start)
        assertEquals(1, mosaicMonths(emptyList(), today, HabitCalendar.GREGORIAN).size)
    }

    @Test
    fun `whole days are counted in the month of the day on screen`() {
        val histories = listOf(history(0L..30L))
        assertEquals(26, wholeDays(histories, today, today, HabitCalendar.GREGORIAN))
        assertEquals(5, wholeDays(histories, LocalDate.of(2026, 11, 3), today, HabitCalendar.GREGORIAN))
        assertEquals(5, wholeDays(histories, today, today, HabitCalendar.JALALI))
        assertEquals(26, HabitsState(today, histories).today.wholeDays)
    }

    @Test
    fun `the frame has a piece for each finished day without something to avoid`() {
        val avoid = history(type = HabitType.AVOID, amounts = mapOf(1L to 1.0), age = 3)
        val days = mosaicMonths(listOf(history(), avoid), today, HabitCalendar.GREGORIAN).first().days.associate { it.date to it.kept }
        assertEquals(listOf(false, false, true, true), (0L..3L).map { days[today.minusDays(it)] })
        assertNull(days[today.minusDays(4)])
        // Within the limit it is kept.
        val limited = avoid.copy(habit = avoid.habit.copy(maxTimes = 2, limitPeriod = LimitPeriod.WEEK))
        assertEquals(true, mosaicMonths(listOf(limited), today, HabitCalendar.GREGORIAN).first().days.first { it.date == today.minusDays(1) }.kept)
    }

    @Test
    fun `a pause leaves days without pieces`() {
        val paused = history(pauses = listOf(Pause(today.minusDays(2), today)))
        assertEquals(emptyList<StarPiece>(), starPieces(listOf(paused), today))
    }
}
