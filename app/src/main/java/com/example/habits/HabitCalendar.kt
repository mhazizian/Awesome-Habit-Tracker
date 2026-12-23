package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How days are grouped into months. Everything is stored as a [LocalDate], so switching changes no data. */
enum class HabitCalendar {
    GREGORIAN {
        override fun yearStart(date: LocalDate): LocalDate = date.withDayOfYear(1)

        override fun monthStart(date: LocalDate): LocalDate = date.withDayOfMonth(1)
    },

    /** The Solar Hijri calendar of Iran. */
    JALALI {
        override fun yearStart(date: LocalDate): LocalDate {
            val guess = date.year - 621
            return jalaliNewYear(guess).takeIf { it <= date } ?: jalaliNewYear(guess - 1)
        }

        override fun monthStart(date: LocalDate): LocalDate {
            val newYear = yearStart(date)
            val day = ChronoUnit.DAYS.between(newYear, date)
            // Six months of 31 days, then months of 30.
            return newYear.plusDays(if (day < 186) day / 31 * 31 else 186 + (day - 186) / 30 * 30)
        }
    }, ;

    /** The first day of the year that [date] is in. */
    abstract fun yearStart(date: LocalDate): LocalDate

    /** The first day of the month that [date] is in. */
    abstract fun monthStart(date: LocalDate): LocalDate

    fun nextMonth(date: LocalDate): LocalDate = monthStart(monthStart(date).plusDays(31))

    fun nextYear(date: LocalDate): LocalDate = yearStart(yearStart(date).plusDays(370))

    fun previousMonth(date: LocalDate): LocalDate = monthStart(monthStart(date).minusDays(1))

    /** Starting with 1. */
    fun dayOfMonth(date: LocalDate): Int = ChronoUnit.DAYS.between(monthStart(date), date).toInt() + 1
}

/** 1 Farvardin, from the 33-year cycle of leap years. It matches the official calendar for the years 1244 to 1472 (1865 to 2093). */
private fun jalaliNewYear(year: Int): LocalDate =
    LocalDate.ofEpochDay(365L * (year - 1) + Math.floorDiv(8 * year + 21, 33) - 492_268)

fun weekFrom(first: DayOfWeek): List<DayOfWeek> = List(7) { first.plus(it.toLong()) }

/** The weeks of a calendar page for the month of [date], with null for the cells outside the month. */
fun monthWeeks(date: LocalDate, firstDay: DayOfWeek, calendar: HabitCalendar = HabitCalendar.GREGORIAN): List<List<LocalDate?>> {
    val start = calendar.monthStart(date)
    val before = Math.floorMod(start.dayOfWeek.value - firstDay.value, 7)
    val days = List<LocalDate?>(before) { null } + dates(start, calendar.nextMonth(start).minusDays(1))
    return days.chunked(7) { week -> week + List(7 - week.size) { null } }
}
