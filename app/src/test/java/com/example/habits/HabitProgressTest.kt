package com.example.habits

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.habits.DayMark.DONE
import com.example.habits.DayMark.NOT_SCHEDULED
import com.example.habits.DayMark.OPEN
import com.example.habits.DayMark.SKIPPED
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        val tuesday = state.on(wednesday.minusDays(1)) // missed, so not "still open" as today would be
        assertEquals(0, tuesday.scheduled.single().streak)
        val monday = state.on(wednesday.minusDays(9))
        // The week chart can go back to the first day of the oldest habit, and is the same on every day.
        assertEquals(state.histories.minOf { it.habit.createdOn }, monday.shares.first)
        assertEquals(state.today.shares.week(wednesday), monday.shares.week(wednesday))
        assertEquals(1, monday.dueCount) // the other one was skipped
        assertEquals(listOf(null, DayEntry.Skipped), monday.scheduled.map { it.entry })
    }

    @Test
    fun `sorting and hiding`() {
        fun row(name: String, mark: DayMark) = HabitRow(0, name, listOf(mark), 0, entry = null)
        val rows = listOf(row("b", DONE), row("C", OPEN), row("a", SKIPPED), row("d", OPEN))
        fun names(options: HomeOptions) = options.sort(rows).filter(options::shows).joinToString("") { it.name }
        assertEquals("Cdba", names(HomeOptions()))
        assertEquals("Cdab", names(HomeOptions(HabitOrder.NAME)))
        assertEquals("bCad", names(HomeOptions(finishedLast = false)))
        assertEquals("abCd", names(HomeOptions(HabitOrder.NAME, finishedLast = false)))
        assertEquals(HabitOrder.OWN, HabitOrder.of("UNFINISHED_FIRST")) // stored by version 1.1
        assertEquals("Cd", names(HomeOptions(hideFinished = true)))
    }

    @Test
    fun `groups by time of day`() {
        fun row(name: String, mark: DayMark, part: DayPart, type: HabitType = HabitType.ONCE) = HabitRow(0, name, listOf(mark), 0, type, dayPart = part)
        val rows = listOf(
            row("any", OPEN, DayPart.ANY), row("late", OPEN, DayPart.EVENING), row("walk", DONE, DayPart.MORNING),
            row("tea", OPEN, DayPart.EVENING), row("snack", DayMark.CLEAN, DayPart.MORNING, HabitType.AVOID),
        )
        fun names(options: HomeOptions, of: List<HabitRow> = rows) =
            options.groups(of).joinToString("; ") { (part, habits) -> "$part: " + habits.joinToString { it.name } }
        // Nothing is left for the morning, so it goes down.
        assertEquals("EVENING: late, tea; ANY: any; MORNING: snack, walk", names(HomeOptions()))
        assertEquals("MORNING: walk, snack; EVENING: late, tea; ANY: any", names(HomeOptions(finishedLast = false)))
        assertEquals("null: any, late, tea, snack, walk", names(HomeOptions(byTime = false)))
        assertEquals("null: any", names(HomeOptions(), rows.take(1))) // no headings before a time was chosen
        assertEquals(listOf("late", "tea", "any", "snack", "walk"), HomeOptions().sort(rows).map { it.name })
    }

    @Test
    fun `a divider stands where what is left to do ends`() {
        fun row(id: Long, mark: DayMark, part: DayPart = DayPart.ANY, type: HabitType = HabitType.ONCE) = HabitRow(id, "", listOf(mark), 0, type, dayPart = part)
        fun dividers(vararg rows: HabitRow, options: HomeOptions = HomeOptions()) = options.dividers(options.groups(rows.toList()))
        val avoid = row(9, DayMark.CLEAN, type = HabitType.AVOID)
        assertEquals(setOf(1L), dividers(row(1, DONE), row(2, OPEN), avoid, row(3, SKIPPED)))
        assertEquals(emptySet<Long>(), dividers(row(1, DONE), row(2, OPEN), options = HomeOptions(finishedLast = false)))
        assertEquals(emptySet<Long>(), dividers(row(1, OPEN), avoid))
        assertEquals(emptySet<Long>(), dividers(avoid, row(1, DONE))) // nothing is left
        // One in the evening, which is not over, and none above the morning, which follows what is finished.
        val evening = arrayOf(row(1, OPEN, DayPart.EVENING), row(2, DONE, DayPart.EVENING))
        assertEquals(setOf(2L), dividers(row(3, DONE, DayPart.MORNING), *evening))
        assertEquals(setOf(3L), dividers(row(3, DONE, DayPart.MORNING), evening[0]))
    }

    @Test
    fun `dragged habits only change places among themselves`() {
        assertEquals(listOf(5L, 2L, 1L, 4L, 3L), listOf(1L, 2L, 3L, 4L, 5L).rearranged(listOf(5, 1, 3)) { it })
        assertEquals(listOf(2L, 1L), listOf(1L, 2L).rearranged(listOf(2, 7, 1)) { it }) // one is gone
    }

    private fun typed(type: HabitType, amounts: Map<Long, DayEntry.Amount>, target: Double = 8.0, createdOn: LocalDate = wednesday.minusDays(30)) =
        habitsState(
            listOf(habit(createdOn = createdOn).copy(type = type, target = target)),
            amounts.map { (ago, day) -> Completion(1, wednesday.minusDays(ago), day.amount, day.target) },
            emptyList(),
            emptyList(),
            wednesday,
        ).histories.single()

    @Test
    fun `only reaching the target counts for the streak but parts count in the share`() {
        fun glasses(amount: Double, target: Double = 8.0) = DayEntry.Amount(amount, target)
        // The target was 4 until three days ago.
        val history = typed(HabitType.COUNT, mapOf(0L to glasses(6.0), 1L to glasses(9.0), 2L to glasses(8.0), 3L to glasses(4.0, 4.0), 4L to glasses(2.0, 4.0)))
        assertEquals(Streaks(3, 3), history.streaks(wednesday))
        assertEquals(OPEN, history.mark(wednesday.minusDays(4)))
        assertEquals(Share(3, 4, 3.5), share(listOf(history), wednesday.minusDays(4), wednesday, wednesday))
        assertEquals(Share(0, 1, 0.75), share(listOf(history), wednesday, wednesday, wednesday, countOpenToday = true))
        assertEquals(88, Share(3, 4, 3.5).percent)
    }

    @Test
    fun `a habit to avoid counts days without it and never enters the totals`() {
        val history = typed(HabitType.AVOID, mapOf(3L to DayEntry.Amount(2.0), 10L to DayEntry.Amount(1.0)), createdOn = wednesday.minusDays(12))
        // The two days since, without today, which is not over; and at most the six in between.
        assertEquals(Streaks(2, 6), history.streaks(wednesday))
        assertEquals(DayMark.OCCURRED, history.mark(wednesday.minusDays(3)))
        assertEquals(DayMark.CLEAN, history.mark(wednesday))
        assertEquals(NOT_SCHEDULED, history.mark(wednesday.minusDays(13)))
        assertEquals(Share(0, 0), share(listOf(history), wednesday.minusDays(12), wednesday, wednesday, countOpenToday = true))
        val day = HabitsState(wednesday, listOf(history)).today
        assertEquals(0, day.dueCount)
        assertEquals(false, day.scheduled.single().finished)
        assertEquals(0, typed(HabitType.AVOID, mapOf(0L to DayEntry.Amount(1.0))).streaks(wednesday).current)
    }

    @Test
    fun `a category filter that no longer exists shows everything`() {
        val histories = listOf("Work", "", "Health", "Work").mapIndexed { index, category ->
            HabitHistory(habit(id = index.toLong()).copy(category = category), emptySet(), emptyList())
        }
        val state = HabitsState(wednesday, histories)
        assertEquals(listOf("Health", "Work"), state.categories)
        assertEquals(listOf(0L, 3L), state.of("Work").histories.map { it.habit.id })
        assertEquals(state, state.of("Gone"))
        assertEquals(state, state.of(null))
    }

    @Test
    fun `habits have the colour of their category`() {
        val habits = listOf("Work", "", "Health").mapIndexed { index, category -> habit(id = index.toLong()).copy(category = category) }
        val colors = listOf(CategoryColor("Work", HabitColor.BLUE), CategoryColor("Gone", HabitColor.RED))
        val state = habitsState(habits, emptyList(), emptyList(), emptyList(), wednesday, colors)
        assertEquals(listOf(HabitColor.BLUE, HabitColor.SAFFRON, HabitColor.SAFFRON), state.today.scheduled.map { it.color })
        assertEquals(listOf("Health" to HabitColor.SAFFRON, "Work" to HabitColor.BLUE), state.categoryColors.toList())
        assertEquals(HabitColor.PINK, unusedColor(listOf(HabitColor.RED, HabitColor.BLUE)))
        assertEquals(HabitColor.SAFFRON, unusedColor(HabitColor.entries))
    }

    @Test
    fun `typed amounts are read in any script`() {
        assertEquals(1.5, parseAmount("1,5", wholeOnly = false)!!, 0.0)
        assertEquals(12.5, parseAmount("\u06F1\u06F2\u066B\u06F5", wholeOnly = false)!!, 0.0)
        assertEquals(3.0, parseAmount(" 3 ", wholeOnly = true)!!, 0.0)
        for (bad in listOf("1.5", "-1", "x", "", "1e3")) assertEquals(null, parseAmount(bad, wholeOnly = true))
        assertEquals("1.25", formatAmount(1.25, Locale.US))
        for (locale in listOf(Locale.US, Locale.GERMANY, Locale.forLanguageTag("fa-IR"))) {
            assertEquals(1234.5, parseAmount(editableAmount(1234.5, locale), wholeOnly = false)!!, 0.0)
        }
    }

    @Test
    fun `habit colours are readable on both backgrounds`() {
        fun contrast(a: Color, b: Color): Double {
            val (dark, light) = listOf(a.luminance() + 0.05, b.luminance() + 0.05).sorted()
            return light / dark
        }
        for (color in HabitColor.entries) {
            assertTrue("$color light", contrast(color.light, Color(0xFFFFF9F1)) >= 4.5)
            assertTrue("$color tick", contrast(color.light, Color.White) >= 4.5)
            assertTrue("$color dark", contrast(color.dark, Color(0xFF17130D)) >= 4.5)
            // On a row that is done, and for the moment that the colour spreads over it.
            for ((colors, own) in listOf(LightColors to color.light, DarkColors to color.dark)) {
                val tint = own.copy(alpha = TINT).compositeOver(colors.background)
                assertTrue("$color tint", contrast(colors.onSurfaceVariant, tint) >= 4.5)
                assertTrue("$color on tint", contrast(own, tint) >= 4.5)
                assertTrue("$color wash", contrast(colors.onSurface, own.copy(alpha = WASH).compositeOver(tint)) >= 4.5)
            }
        }
        for (level in DayLevel.entries) {
            assertTrue("$level light", contrast(level.light, Color(0xFFEEE1D1)) >= 3)
            assertTrue("$level dark", contrast(level.dark, Color(0xFF342C22)) >= 3)
        }
        for (colors in listOf(LightColors, DarkColors)) {
            assertTrue(contrast(colors.error, colors.background) >= 4.5)
            assertTrue(contrast(colors.onError, colors.error) >= 4.5)
            assertTrue(contrast(colors.onErrorContainer, colors.errorContainer) >= 4.5)
        }
        assertTrue(contrast(DayLevel.ALL.light, Color.White) >= 4.5)
        assertTrue(contrast(DayLevel.ALL.dark, Color(0xFF17130D)) >= 4.5)
    }

    @Test
    fun `only a day with everything done has the best level`() {
        val levels = listOf(0, 1, 2, 5, 6, 8, 9, 11, 12).map { dayLevel(Share(it, 12)) }
        assertEquals(
            listOf(DayLevel.LOW, DayLevel.LOW, DayLevel.LOW, DayLevel.SOME, DayLevel.HALF, DayLevel.HALF, DayLevel.MOST, DayLevel.MOST, DayLevel.ALL),
            levels,
        )
        assertEquals(DayLevel.MOST, dayLevel(Share(11, 12, 11.99))) // a glass short of all
    }

    @Test
    fun `calendar weeks are complete and start on the chosen day`() {
        val december = monthWeeks(LocalDate.of(2026, 12, 23), SUNDAY) // the 1st is a Tuesday
        assertEquals(listOf(null, null, LocalDate.of(2026, 12, 1)), december.first().take(3))
        assertEquals(listOf(LocalDate.of(2026, 12, 31), null, null), december.last().takeLast(3))
        assertEquals(31, december.flatten().count { it != null })
        assertEquals(4, monthWeeks(LocalDate.of(2027, 2, 1), MONDAY).size) // exactly four weeks
        for (first in everyDay) assertEquals(setOf(7), monthWeeks(LocalDate.of(2026, 8, 31), first).map { it.size }.toSet())
    }
}
