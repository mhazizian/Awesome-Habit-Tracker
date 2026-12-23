package com.example.habits

import com.example.habits.DayMark.DONE
import com.example.habits.DayMark.NOT_SCHEDULED
import com.example.habits.DayMark.OPEN
import com.example.habits.DayMark.SKIPPED
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate
import java.time.YearMonth
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitProgressTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private val everyDay = DayOfWeek.entries.toSet()
    private val weekdaysOnly = everyDay - SATURDAY - SUNDAY

    private fun habit(days: Set<DayOfWeek> = everyDay, createdOn: LocalDate = LocalDate.of(2020, 1, 1), id: Long = 1) =
        Habit(id = id, name = "Read", weekdays = days, createdOn = createdOn)

    private fun daysAgo(vararg days: Long) = days.map { wednesday.minusDays(it) }.toSet()

    private fun streak(habit: Habit, done: Set<LocalDate>, today: LocalDate) =
        HabitHistory(habit, done, emptyList()).streaks(today).current

    private fun dayMark(habit: Habit, done: Set<LocalDate>, date: LocalDate) =
        HabitHistory(habit, done, emptyList()).mark(date)

    private fun todayState(habits: List<Habit>, completions: List<Completion>, today: LocalDate) =
        habitsState(habits, completions, emptyList(), emptyList(), today).today

    @Test
    fun `streak is zero without completions`() {
        assertEquals(0, streak(habit(), emptySet(), wednesday))
    }

    @Test
    fun `today adds to the streak when done and does not break it while open`() {
        assertEquals(2, streak(habit(), daysAgo(1, 2), wednesday))
        assertEquals(3, streak(habit(), daysAgo(0, 1, 2), wednesday))
    }

    @Test
    fun `a missed scheduled day ends the streak`() {
        assertEquals(1, streak(habit(), daysAgo(0, 2, 3), wednesday))
        assertEquals(0, streak(habit(), daysAgo(2, 3), wednesday))
    }

    @Test
    fun `unscheduled days neither break nor add to the streak`() {
        // Thursday to Wednesday, including a Saturday that was done although not scheduled.
        assertEquals(5, streak(habit(weekdaysOnly), daysAgo(0, 1, 2, 4, 5, 6), wednesday))
    }

    @Test
    fun `a weekly habit counts one per week`() {
        assertEquals(3, streak(habit(setOf(MONDAY)), daysAgo(2, 9, 16), wednesday))
    }

    @Test
    fun `streak continues over leap day and new year`() {
        val march = LocalDate.of(2028, 3, 1)
        assertEquals(3, streak(habit(), setOf(march, LocalDate.of(2028, 2, 29), LocalDate.of(2028, 2, 28)), march))
        val newYear = LocalDate.of(2027, 1, 1)
        assertEquals(2, streak(habit(), setOf(newYear, LocalDate.of(2026, 12, 31)), newYear))
    }

    @Test
    fun `week runs from six days ago to today`() {
        val state = todayState(
            listOf(habit(weekdaysOnly)),
            daysAgo(6, 5, 1).map { Completion(1, it) },
            wednesday,
        )
        assertEquals(
            listOf(DONE, DONE, NOT_SCHEDULED, NOT_SCHEDULED, OPEN, DONE, OPEN),
            state.scheduled.single().week,
        )
    }

    @Test
    fun `days before the start date are not missed`() {
        val new = habit(createdOn = wednesday)
        assertEquals(NOT_SCHEDULED, dayMark(new, emptySet(), wednesday.minusDays(1)))
        assertEquals(DONE, dayMark(new, daysAgo(1), wednesday.minusDays(1)))
        assertEquals(OPEN, dayMark(new, emptySet(), wednesday))
    }

    @Test
    fun `only habits scheduled today count towards progress`() {
        val state = todayState(
            listOf(habit(id = 1), habit(setOf(MONDAY), id = 2), habit(id = 3)),
            listOf(Completion(3, wednesday), Completion(2, wednesday.minusDays(2))),
            wednesday,
        )
        assertEquals(listOf(1L to false, 3L to true), state.scheduled.map { it.id to it.done })
        assertEquals(listOf(2L), state.notScheduled.map { it.id })
        assertEquals(1, state.doneCount)
    }

    @Test
    fun `stored weekdays and dates keep their meaning`() {
        val converters = Converters()
        for (days in listOf(everyDay, weekdaysOnly, setOf(MONDAY), setOf(SUNDAY))) {
            assertEquals(days, converters.bitsToWeekdays(converters.weekdaysToBits(days)))
        }
        assertEquals(1, converters.weekdaysToBits(setOf(MONDAY)))
        assertEquals(64, converters.weekdaysToBits(setOf(SUNDAY)))
        assertEquals("2026-12-23", converters.dateToText(wednesday))
        assertEquals(wednesday, converters.textToDate("2026-12-23"))
    }

    @Test
    fun `date picker dates do not shift with the time zone`() {
        val zone = TimeZone.getDefault()
        try {
            for (id in listOf("Pacific/Kiritimati", "America/Toronto", "Asia/Tehran")) {
                TimeZone.setDefault(TimeZone.getTimeZone(id))
                assertEquals(wednesday, utcMillisToDate(wednesday.toUtcMillis()))
                assertEquals(0L, LocalDate.of(1970, 1, 1).toUtcMillis())
            }
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun `week starts on the chosen day`() {
        assertEquals(everyDay.toList(), weekFrom(MONDAY))
        assertEquals(listOf(SATURDAY, SUNDAY, MONDAY), weekFrom(SATURDAY).take(3))
    }

    @Test
    fun `longest streak is kept after a miss`() {
        assertEquals(Streaks(1, 3), HabitHistory(habit(), daysAgo(0, 2, 3, 4, 9), emptyList()).streaks(wednesday))
        assertEquals(Streaks(0, 0), HabitHistory(habit(), daysAgo(-1), emptyList()).streaks(wednesday))
    }

    @Test
    fun `earlier days keep the schedule they had`() {
        // Mondays only until two days ago (Monday), every day since.
        val changed = HabitHistory(
            habit(everyDay),
            daysAgo(1, 2, 9),
            listOf(PastSchedule(1, wednesday.minusDays(2), setOf(MONDAY))),
        )
        assertEquals(NOT_SCHEDULED, changed.mark(wednesday.minusDays(3)))
        assertEquals(OPEN, changed.mark(wednesday.minusDays(16)))
        assertEquals(OPEN, changed.mark(wednesday))
        assertEquals(Streaks(3, 3), changed.streaks(wednesday))
    }

    @Test
    fun `a skipped day neither breaks nor adds to the streak`() {
        val history = HabitHistory(habit(), daysAgo(1, 2, 4), emptyList(), skipped = daysAgo(0, 3))
        assertEquals(Streaks(3, 3), history.streaks(wednesday))
        assertEquals(SKIPPED, history.mark(wednesday.minusDays(3)))
        assertEquals(Share(3, 3), share(listOf(history), wednesday.minusDays(4), wednesday, wednesday))
        // Only a day on which the habit is due can be skipped.
        assertEquals(NOT_SCHEDULED, history.copy(habit = habit(setOf(MONDAY))).mark(wednesday))
    }

    @Test
    fun `an earlier day shows its own list and the streak it had`() {
        val state = habitsState(
            listOf(habit(id = 1), habit(setOf(MONDAY), id = 2), habit(createdOn = wednesday, id = 3)),
            listOf(4L, 3L, 0L).map { Completion(1, wednesday.minusDays(it)) },
            emptyList(),
            listOf(Skip(2, wednesday.minusDays(9))),
            wednesday,
        )
        val sunday = state.on(wednesday.minusDays(3))
        assertEquals(listOf(1L), sunday.scheduled.map { it.id })
        assertEquals(2, sunday.scheduled.single().streak)
        assertEquals(wednesday, sunday.squares.last().date)
        val tuesday = state.on(wednesday.minusDays(1)) // missed, so not "still open" as today would be
        assertEquals(0, tuesday.scheduled.single().streak)
        val monday = state.on(wednesday.minusDays(9))
        assertEquals(wednesday.minusDays(7), monday.squares.last().date)
        assertEquals(1, monday.dueCount) // the other one was skipped
        assertEquals(listOf(null, DayEntry.SKIPPED), monday.scheduled.map { it.entry })
    }

    @Test
    fun `sorting and hiding`() {
        fun row(name: String, mark: DayMark) = HabitRow(0, name, listOf(mark), 0)
        val rows = listOf(row("b", DONE), row("C", OPEN), row("a", SKIPPED), row("d", OPEN))
        fun names(options: HomeOptions) = options.sort(rows).filter(options::shows).joinToString("") { it.name }
        assertEquals("bCad", names(HomeOptions()))
        assertEquals("abCd", names(HomeOptions(HabitOrder.NAME)))
        assertEquals("Cdba", names(HomeOptions(HabitOrder.UNFINISHED_FIRST)))
        assertEquals("Cd", names(HomeOptions(hideFinished = true)))
    }

    @Test
    fun `calendar weeks are complete and start on the chosen day`() {
        val december = monthWeeks(YearMonth.of(2026, 12), SUNDAY) // the 1st is a Tuesday
        assertEquals(listOf(null, null, LocalDate.of(2026, 12, 1)), december.first().take(3))
        assertEquals(listOf(LocalDate.of(2026, 12, 31), null, null), december.last().takeLast(3))
        assertEquals(31, december.flatten().count { it != null })
        assertEquals(4, monthWeeks(YearMonth.of(2027, 2), MONDAY).size) // exactly four weeks
        for (first in everyDay) assertEquals(setOf(7), monthWeeks(YearMonth.of(2026, 8), first).map { it.size }.toSet())
    }
}
