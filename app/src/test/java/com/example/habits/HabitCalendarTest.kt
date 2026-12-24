package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitCalendarTest {
    private val jalali = HabitCalendar.JALALI

    @Test
    fun `jalali years start on the official days`() {
        val newYears = listOf(
            "2017-03-21", "2018-03-21", "2019-03-21", "2020-03-20", "2021-03-21", "2022-03-21",
            "2023-03-21", "2024-03-20", "2025-03-21", "2026-03-21", "2027-03-21", "2028-03-20",
        ).map(LocalDate::parse)
        for (day in newYears) {
            assertEquals(day, jalali.monthStart(day))
            assertEquals(1, jalali.dayOfMonth(day))
            assertEquals(day.minusDays(1), jalali.previousMonth(day).plusDays(jalali.dayOfMonth(day.minusDays(1)) - 1L))
        }
        // Esfand has 30 days in the leap years 1399 and 1403, and 29 otherwise.
        assertEquals(30, jalali.dayOfMonth(LocalDate.of(2021, 3, 20)))
        assertEquals(30, jalali.dayOfMonth(LocalDate.of(2025, 3, 20)))
        assertEquals(29, jalali.dayOfMonth(LocalDate.of(2026, 3, 20)))
    }

    @Test
    fun `jalali months of 1405`() {
        assertEquals(2, jalali.dayOfMonth(LocalDate.of(2026, 12, 23))) // 2 Dey
        assertEquals(LocalDate.of(2026, 12, 22), jalali.monthStart(LocalDate.of(2026, 12, 23)))
        val months = generateSequence(LocalDate.of(2026, 3, 21), jalali::nextMonth).take(13).toList()
        assertEquals(List(6) { 31L } + List(5) { 30L } + 29L, months.zipWithNext { a, b -> b.toEpochDay() - a.toEpochDay() })
        assertEquals(months.dropLast(1), months.drop(1).map(jalali::previousMonth))
    }

    @Test
    fun `days follow each other in both calendars`() {
        for (calendar in HabitCalendar.entries) {
            for (day in dates(LocalDate.of(1990, 1, 1), LocalDate.of(2060, 1, 1))) {
                val next = calendar.dayOfMonth(day.plusDays(1))
                val number = calendar.dayOfMonth(day)
                assertEquals("$calendar $day", if (next == 1) 1 else number + 1, next)
                if (next == 1) assert(number in 28..31)
            }
        }
    }

    @Test
    fun `a jalali page starts on the chosen day`() {
        val dey = monthWeeks(LocalDate.of(2026, 12, 23), DayOfWeek.SATURDAY, jalali) // the 1st is a Tuesday
        assertEquals(listOf(null, null, null, LocalDate.of(2026, 12, 22)), dey.first().take(4))
        assertEquals(30, dey.flatten().count { it != null })
    }

    @Test
    fun `statistics use jalali months`() {
        val today = LocalDate.of(2026, 12, 23)
        val history = HabitHistory(
            Habit(1, "Read", DayOfWeek.entries.toSet(), today.minusDays(400)),
            dates(today.minusDays(400), today).toSet(),
            emptyList(),
        )
        val months = Statistics(listOf(history), Period.YEAR, today, DayOfWeek.SATURDAY, jalali).points
        assertEquals(
            listOf(TrendPoint(LocalDate.of(2026, 11, 22), Share(30, 30)), TrendPoint(LocalDate.of(2026, 12, 22), Share(32, 32), merged = true)),
            months.takeLast(2),
        )
    }
}
