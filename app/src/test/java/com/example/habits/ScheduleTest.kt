package com.example.habits

import com.example.habits.DayMark.DONE
import com.example.habits.DayMark.FREE
import com.example.habits.DayMark.NOT_SCHEDULED
import com.example.habits.DayMark.OPEN
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private val everyDay = DayOfWeek.entries.toSet()
    private val long = LocalDate.of(2020, 1, 1)

    private fun history(
        pattern: Pattern,
        done: Iterable<LocalDate> = emptyList(),
        start: LocalDate = long,
        past: List<PastSchedule> = emptyList(),
        weekStart: DayOfWeek = MONDAY,
        calendar: HabitCalendar = HabitCalendar.GREGORIAN,
    ) = HabitHistory(Habit(1, "Swim", everyDay, start, pattern = pattern), done.toSet(), past, weekStart = weekStart, calendar = calendar)

    private fun december(vararg days: Int) = days.map { LocalDate.of(2026, 12, it) }

    private fun dueDays(history: HabitHistory, from: LocalDate, to: LocalDate) = dates(from, to).filter(history::isDue).map { it.dayOfMonth }

    @Test
    fun `an interval counts from the start date, or from its own day`() {
        val everyThird = Pattern(Rhythm.INTERVAL, 3)
        val history = history(everyThird, start = LocalDate.of(2026, 12, 2))
        assertEquals(listOf(2, 5, 8, 11), dueDays(history, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 12)))
        val moved = history(everyThird.copy(anchor = LocalDate.of(2026, 12, 10)), start = LocalDate.of(2026, 12, 2))
        assertEquals(listOf(4, 7, 10, 13), dueDays(moved, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14)))
        // Across a leap day and new year.
        assertEquals(listOf(27, 1), dueDays(history(everyThird, start = LocalDate.of(2028, 2, 27)), LocalDate.of(2028, 2, 27), LocalDate.of(2028, 3, 2)))
        // A streak counts the days it was due.
        assertEquals(Streaks(2, 3), history.copy(done = december(2, 5, 8, 14, 17).toSet()).streaks(LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun `an interval is counted from the last time it was done`() {
        val start = LocalDate.of(2026, 12, 10)
        fun day(day: Int) = LocalDate.of(2026, 12, day)
        fun marks(history: HabitHistory, from: Int, to: Int) = (from..to).map { history.mark(day(it)) }
        val everyOther = Pattern(Rhythm.INTERVAL, 2)
        // Missed on the 14th, and done a day late.
        val late = history(everyOther, december(10, 12, 15, 17), start)
        assertEquals(listOf(OPEN, DONE, NOT_SCHEDULED, DONE, NOT_SCHEDULED, OPEN, FREE, OPEN), marks(late, 14, 21))
        assertEquals(Streaks(2, 2), late.streaks(day(18)))
        assertEquals(Share(4, 5), share(listOf(late), start, day(18), day(18)))
        // On the late day it is listed with its button, but is neither left to do nor reminded of.
        val then = HabitsState(day(15), listOf(history(everyOther, december(10, 12), start)))
        assertEquals(FREE, then.today.scheduled.single().mark)
        assertEquals(false, then.today.scheduled.single().canSkip)
        assertEquals(0, then.today.dueCount)
        assertEquals(false, then.histories.single().needsReminder(day(15)))
        assertEquals(true, then.histories.single().needsReminder(day(16)))
        // Early, or every day, also counts.
        val early = history(everyOther, december(10, 11, 13), start)
        assertEquals(listOf(NOT_SCHEDULED, DONE, NOT_SCHEDULED, OPEN), marks(early, 12, 15))
        assertEquals(Streaks(3, 3), early.streaks(day(14)))
        // A skipped or paused day was not missed, so nothing is late after it.
        val open = history(everyOther, december(10), start)
        assertEquals(listOf(NOT_SCHEDULED, OPEN), marks(open.copy(skipped = setOf(day(12))), 13, 14))
        assertEquals(listOf(NOT_SCHEDULED, OPEN), marks(open.copy(pauses = listOf(Pause(day(12), day(12)))), 13, 14))
        // After the end, and while archived, nothing is late either.
        assertEquals(NOT_SCHEDULED, history(everyOther.copy(endsOn = day(12)), december(10), start).mark(day(13)))
        assertEquals(NOT_SCHEDULED, open.copy(habit = open.habit.copy(archived = true)).mark(day(13)))
        // What was done before the first day does not move it.
        assertEquals(OPEN, history(everyOther, december(9), start).mark(start))
    }

    @Test
    fun `days of the month fall on the last one of a shorter month`() {
        val history = history(Pattern(Rhythm.MONTH_DAYS, monthDays = setOf(1, 30, 31)))
        assertEquals(listOf(1, 28), dueDays(history, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28)))
        assertEquals(listOf(1, 30), dueDays(history, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
        assertEquals(listOf(1, 30, 31), dueDays(history, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun `days of the month keep the calendar they were chosen in`() {
        val firstOfDey = LocalDate.of(2026, 12, 22)
        for (setting in HabitCalendar.entries) {
            val history = history(Pattern(Rhythm.MONTH_DAYS, monthDays = setOf(1), calendar = HabitCalendar.JALALI), calendar = setting)
            assertEquals(listOf(firstOfDey), dates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).filter(history::isDue))
        }
    }

    @Test
    fun `no single day is missed when any day will do`() {
        val history = history(Pattern(Rhythm.PER_WEEK, 2), december(21))
        assertEquals(DONE, history.mark(LocalDate.of(2026, 12, 21)))
        assertEquals(FREE, history.mark(wednesday))
        assertEquals(FREE, history.mark(LocalDate.of(2026, 12, 15)))
        assertEquals(Goal(1, 2, StreakUnit.WEEKS), history.goal(wednesday))
        assertEquals(Goal(0, 2, StreakUnit.WEEKS), history.goal(LocalDate.of(2026, 12, 20)))
        val state = HabitsState(wednesday, listOf(history, history.copy(done = december(21, 22).toSet())))
        assertEquals(0, state.today.dueCount) // nothing has to be done today
        assertEquals(listOf(false, true), state.today.scheduled.map { it.finished })
        // As it stood on Monday, before the second time. Done that day is finished for that day.
        val monday = state.on(LocalDate.of(2026, 12, 21)).scheduled
        assertEquals(listOf(1, 1), monday.map { it.goal?.done })
        assertEquals(listOf(true, true), monday.map { it.finished })
    }

    @Test
    fun `the streak counts weeks that reached the number`() {
        // Weeks from Monday: 30 Nov (2), 7 Dec (1), 14 Dec (3), 21 Dec (1 so far).
        val done = december(1, 2, 9, 14, 15, 20, 21)
        val history = history(Pattern(Rhythm.PER_WEEK, 2), done)
        assertEquals(Streaks(1, 1), history.streaks(wednesday)) // this week is still open
        assertEquals(Streaks(2, 2), history.copy(done = done.toSet() + wednesday).streaks(wednesday))
        assertEquals(0, history.streaks(wednesday, until = LocalDate.of(2026, 12, 13)).current)
        assertEquals(1, history.streaks(wednesday, until = LocalDate.of(2026, 12, 12)).current) // the week was not over then
        assertEquals(
            listOf(
                Run(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6), 1),
                Run(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20), 1, ongoing = true),
            ),
            history.runs(wednesday),
        )
        // From Saturday, the 20th and 21st are in one week.
        assertEquals(Goal(2, 2, StreakUnit.WEEKS), history.copy(weekStart = SATURDAY).goal(wednesday))
    }

    @Test
    fun `months follow the chosen calendar`() {
        val pattern = Pattern(Rhythm.PER_MONTH, 2)
        val done = december(21, 22, 23) // 30 Azar, 1 and 2 Dey
        assertEquals(Goal(3, 2, StreakUnit.MONTHS), history(pattern, done).goal(wednesday))
        val jalali = history(pattern, done, calendar = HabitCalendar.JALALI)
        assertEquals(Goal(2, 2, StreakUnit.MONTHS), jalali.goal(wednesday))
        assertEquals(1, jalali.streaks(wednesday).current) // Azar had only one
        assertEquals(1, jalali.missingOn(LocalDate.of(2026, 12, 21)))
    }

    @Test
    fun `a week that was cut short cannot be missed`() {
        val pattern = Pattern(Rhythm.PER_WEEK, 3)
        val sunday = LocalDate.of(2026, 12, 13)
        assertEquals(3, history(pattern).missingOn(sunday))
        assertEquals(0, history(pattern).missingOn(sunday.minusDays(1)))
        assertEquals(0, history(pattern, start = LocalDate.of(2026, 12, 8)).missingOn(sunday))
        assertEquals(3, history(pattern, start = LocalDate.of(2026, 12, 7)).missingOn(sunday))
        assertEquals(0, history(pattern.copy(endsOn = LocalDate.of(2026, 12, 12))).missingOn(sunday))
        fun changedOn(until: Int, old: Pattern) = history(pattern, past = listOf(PastSchedule(1, LocalDate.of(2026, 12, until), everyDay, old)))
        assertEquals(0, changedOn(9, Pattern()).missingOn(sunday))
        assertEquals(3, changedOn(6, Pattern()).missingOn(sunday))
        assertEquals(3, changedOn(9, pattern.copy(endsOn = LocalDate.of(2027, 1, 1))).missingOn(sunday)) // only the end changed
        // It neither breaks the streak nor adds to it.
        val short = history(pattern, december(1, 2, 3, 14, 15, 16), past = listOf(PastSchedule(1, LocalDate.of(2026, 12, 9), everyDay, pattern.copy(times = 1))))
        assertEquals(Streaks(2, 2), short.streaks(wednesday))
    }

    @Test
    fun `totals count what weeks lacked but single days do not`() {
        // Three times a week, done twice in each of the last full weeks.
        val done = (0L..12L).flatMap { week -> listOf(1L, 3L).map { LocalDate.of(2026, 12, 14).minusWeeks(week).plusDays(it) } }
        val statistics = Statistics(listOf(history(Pattern(Rhythm.PER_WEEK, 3), done)), Period.MONTHS_3, wednesday, MONDAY)
        // Three such weeks together, because one of them is too little for a percentage.
        assertEquals(Share(6, 9), statistics.points[5].share)
        // The period begins on a Thursday: once of twice was before it, but the week ended in it.
        assertEquals(Share(25, 38), statistics.trend.recent)
        assertEquals(null, statistics.points.last().share) // this week is not over
        assertEquals(true, statistics.days.all { it.share.done == it.share.due })
        assertEquals(0, statistics.weekdays.getValue(DayOfWeek.SUNDAY).due)
    }

    @Test
    fun `nothing is due after the end and the streak stays`() {
        val end = LocalDate.of(2026, 12, 20)
        val history = history(Pattern(endsOn = end), december(18, 19, 20))
        assertEquals(DONE, history.mark(end))
        assertEquals(NOT_SCHEDULED, history.mark(end.plusDays(1)))
        assertEquals(OPEN, history.mark(LocalDate.of(2026, 12, 17)))
        assertEquals(3, history.streaks(wednesday).current)
        assertEquals(1, HabitsState(wednesday, listOf(history)).today.notScheduled.size)
        val avoid = history.copy(habit = history.habit.copy(type = HabitType.AVOID, createdOn = LocalDate.of(2026, 12, 11)), done = emptySet())
        assertEquals(10, avoid.streaks(wednesday).current)
    }

    @Test
    fun `changing from certain days to any day begins a new kind of streak`() {
        val past = listOf(PastSchedule(1, LocalDate.of(2026, 12, 13), everyDay))
        val done = december(9, 10, 11, 12, 13, 14, 15)
        val now = history(Pattern(Rhythm.PER_WEEK, 2), done, past = past)
        assertEquals(Streaks(1, 1), now.streaks(wednesday))
        assertNull(now.goal(LocalDate.of(2026, 12, 13)))
        // And back: the time in between neither breaks the streak nor adds to it.
        val back = history(Pattern(), done, past = past + PastSchedule(1, LocalDate.of(2026, 12, 22), everyDay, Pattern(Rhythm.PER_WEEK, 2)))
        assertEquals(Streaks(5, 5), back.streaks(wednesday))
    }

    @Test
    fun `stored days of the month keep their meaning`() {
        val converters = Converters()
        for (days in listOf(emptySet(), setOf(1), setOf(31), (1..31).toSet())) {
            assertEquals(days, converters.bitsToMonthDays(converters.monthDaysToBits(days)))
        }
        assertEquals(1, converters.monthDaysToBits(setOf(1)))
        assertEquals(1 shl 30, converters.monthDaysToBits(setOf(31)))
    }
}
