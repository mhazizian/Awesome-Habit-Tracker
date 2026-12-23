package com.example.habits

import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TrendsTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private val everyDay = DayOfWeek.entries.toSet()

    private fun history(done: Iterable<Long>, days: Set<DayOfWeek> = everyDay, age: Long = 365, archivedOn: LocalDate? = null) =
        HabitHistory(
            Habit(1, "Read", days, wednesday.minusDays(age), archived = archivedOn != null),
            done.map(wednesday::minusDays).toSet(),
            listOfNotNull(archivedOn?.let { PastSchedule(1, it.minusDays(1), days) }),
        )

    @Test
    fun `an open today is not counted as missed`() {
        assertEquals(Share(27, 27), trend(listOf(history(1L..27L)), wednesday).recent)
        assertEquals(Share(28, 28), trend(listOf(history(0L..27L)), wednesday).recent)
    }

    @Test
    fun `last seven days show progress so far today`() {
        val days = lastSevenDays(listOf(history(listOf(0L, 6L)), history(listOf(6L))), wednesday)
        assertEquals(wednesday.minusDays(6), days.first().date)
        assertEquals(Share(2, 2), days.first().share)
        assertEquals(Share(0, 2), days[1].share)
        assertEquals(DatedShare(wednesday, Share(1, 2)), days.last())
    }

    @Test
    fun `trend compares equal periods that do not overlap`() {
        // All of the last 28 days, and 14 of the 28 before.
        val trend = trend(listOf(history(0L..41L)), wednesday)
        assertEquals(Trend(Share(28, 28), Share(14, 28)), trend)
        assertEquals(50, trend.change)
        assertEquals(-50, Trend(trend.before, trend.recent).change)
    }

    @Test
    fun `nothing due is unknown and not zero`() {
        val new = trend(listOf(history(listOf(0L), age = 0)), wednesday)
        assertEquals(100, new.recent.percent)
        assertEquals(null, new.before.percent)
        assertEquals(null, new.change)
        assertEquals(0, Share(0, 3).percent)
        assertEquals(Share(0, 0), trend(emptyList(), wednesday).recent)
    }

    @Test
    fun `weeks follow the first day and the current one stops today`() {
        val weeks = weeklyShares(listOf(history(0L..9L)), wednesday, MONDAY)
        assertEquals(12, weeks.size)
        assertEquals(DatedShare(LocalDate.of(2026, 12, 21), Share(3, 3)), weeks.last())
        assertEquals(DatedShare(LocalDate.of(2026, 12, 14), Share(7, 7)), weeks[10])
        assertEquals(Share(0, 7), weeks[9].share)
        assertEquals(LocalDate.of(2026, 12, 20), weeklyShares(emptyList(), wednesday, SUNDAY).last().date)
        // The first day of the week itself.
        assertEquals(wednesday, weeklyShares(emptyList(), wednesday, wednesday.dayOfWeek).last().date)
    }

    @Test
    fun `only scheduled days are due and archived days are not`() {
        assertEquals(Share(1, 4), trend(listOf(history(listOf(2L), setOf(MONDAY))), wednesday).recent)
        val archived = history(emptyList(), archivedOn = wednesday.minusDays(7))
        assertEquals(Share(0, 20), trend(listOf(archived), wednesday).recent)
    }
}
