package com.example.habits

import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatisticsTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private val everyDay = DayOfWeek.entries.toSet()

    private fun history(done: Iterable<Long>, days: Set<DayOfWeek> = everyDay, age: Long = 1000, archivedOn: LocalDate? = null, id: Long = 1) =
        HabitHistory(
            Habit(id, "Read", days, wednesday.minusDays(age), archived = archivedOn != null),
            done.map(wednesday::minusDays).toSet(),
            listOfNotNull(archivedOn?.let { PastSchedule(1, it.minusDays(1), days) }),
        )

    private fun statistics(vararg histories: HabitHistory, period: Period = Period.WEEKS_4) =
        Statistics(histories.toList(), period, wednesday, MONDAY)

    @Test
    fun `an open today is not counted as missed`() {
        assertEquals(Share(27, 27), statistics(history(1L..27L)).trend.recent)
        assertEquals(Share(28, 28), statistics(history(0L..27L)).trend.recent)
    }

    @Test
    fun `last seven days show progress so far today`() {
        val days = sevenDays(listOf(history(listOf(0L, 6L)), history(listOf(6L))), wednesday)
        assertEquals(wednesday.minusDays(6), days.first().date)
        assertEquals(Share(2, 2), days.first().share)
        assertEquals(Share(0, 2), days[1].share)
        assertEquals(DatedShare(wednesday, Share(1, 2)), days.last())
    }

    @Test
    fun `every period is compared with an equal one that does not overlap`() {
        // All of the last 28 days, and 14 of the 28 before.
        val trend = statistics(history(0L..41L)).trend
        assertEquals(Trend(Share(28, 28), Share(14, 28)), trend)
        assertEquals(50, trend.change)
        assertEquals(-50, Trend(trend.before, trend.recent).change)
        assertEquals(Trend(Share(91, 91), Share(9, 91)), statistics(history(0L..99L), period = Period.MONTHS_3).trend)
        assertEquals(Trend(Share(364, 364), Share(1, 364)), statistics(history(0L..364L), period = Period.YEAR).trend)
        val all = statistics(history(0L..9L, age = 19), period = Period.ALL)
        assertEquals(Share(10, 20), all.trend.recent)
        assertNull(all.trend.change)
        assertEquals(20, all.days.size)
    }

    @Test
    fun `too few days give no percentage`() {
        assertNull(Share(6, 6).reliablePercent)
        assertEquals(100, Share(7, 7).reliablePercent)
        assertNull(Share(0, 0).percent)
        assertEquals(0, Share(0, 7).reliablePercent)
        assertNull(statistics(history(0L..27L, age = 30)).trend.change) // three days before the period
        assertEquals(Share(0, 0), statistics().trend.recent)
    }

    @Test
    fun `weeks follow the first day and the current one stops today`() {
        val weeks = statistics(history(0L..9L)).weeks!!
        assertEquals(DatedShare(LocalDate.of(2026, 12, 21), Share(3, 3)), weeks.last())
        assertEquals(DatedShare(LocalDate.of(2026, 12, 14), Share(7, 7)), weeks[weeks.lastIndex - 1])
        assertEquals(Share(0, 7), weeks[weeks.lastIndex - 2].share)
        assertEquals(LocalDate.of(2026, 11, 23), weeks.first().date)
        assertNull(statistics(history(0L..9L), period = Period.YEAR).weeks)
        // The first day of the week itself.
        assertEquals(wednesday, Statistics(emptyList(), Period.WEEKS_4, wednesday, WEDNESDAY).weeks!!.last().date)
    }

    @Test
    fun `only scheduled days are due and archived days are not`() {
        assertEquals(Share(1, 4), statistics(history(listOf(2L), setOf(MONDAY))).trend.recent)
        val archived = history(emptyList(), archivedOn = wednesday.minusDays(7))
        assertEquals(Share(0, 20), statistics(archived).trend.recent)
        assertEquals(emptyList<HabitTrend>(), statistics(archived).byHabit)
    }

    @Test
    fun `months are whole and include the last one`() {
        val months = statistics(history(0L..22L)).months // the whole of December so far
        assertEquals(
            listOf(DatedShare(LocalDate.of(2026, 11, 1), Share(0, 30)), DatedShare(LocalDate.of(2026, 12, 1), Share(23, 23))),
            months,
        )
        assertEquals(13, statistics(history(0L..22L), period = Period.YEAR).months.size)
    }

    @Test
    fun `weekday pattern names the extremes only when they are known`() {
        // Everything but Saturdays: 4 of each day in four weeks is too few, 13 in three months is enough.
        val done = (0L..90L).filter { wednesday.minusDays(it).dayOfWeek != SATURDAY }
        val long = statistics(history(done), period = Period.MONTHS_3).weekdays
        assertEquals(Share(0, 13), long[SATURDAY])
        assertEquals(Share(13, 13), long[WEDNESDAY])
        assertEquals(SATURDAY, extremeWeekdays(long)?.second)
        assertNull(extremeWeekdays(statistics(history(done)).weekdays))
        assertNull(extremeWeekdays(statistics(history(0L..90L), period = Period.MONTHS_3).weekdays))
    }

    @Test
    fun `streaks keep their real beginning and skips do not break them`() {
        val history = history((0L..2L) + (4L..5L) + 7L + (20L..40L) + (100L..120L)).let {
            it.copy(skipped = setOf(wednesday.minusDays(6)))
        }
        fun day(ago: Long) = wednesday.minusDays(ago)
        assertEquals(
            listOf(Run(day(40), day(20), 21), Run(day(7), day(4), 3), Run(day(2), day(0), 3, ongoing = true)),
            statistics(history).runs,
        )
        assertEquals(Streaks(3, 21), history.streaks(wednesday))
    }

    @Test
    fun `perfect days need every scheduled habit and today only counts once perfect`() {
        val first = history(1L..10L)
        val second = history((2L..4L) + (6L..9L), id = 2)
        val open = statistics(first, second)
        assertEquals(7, open.perfectDays)
        assertEquals(27, open.countedDays)
        assertEquals(Run(wednesday.minusDays(9), wednesday.minusDays(6), 4), open.longestPerfectRun)
        val done = statistics(history(0L..3L), history(0L..3L, id = 2))
        assertEquals(4, done.perfectDays)
        assertEquals(28, done.countedDays)
        assertEquals(true, done.longestPerfectRun?.ongoing)
        assertNull(statistics(history(emptyList())).longestPerfectRun)
    }

    @Test
    fun `recovery counts misses in a row and leaves out a fresh one`() {
        // Missed: 1 (yesterday, still unknown), 4 (one day), 7 to 9 (three days).
        val done = (0L..27L).toSet() - setOf(0L, 1L, 4L, 7L, 8L, 9L)
        assertEquals(Recovery(2, 1, 2.0), statistics(history(done)).recovery)
        assertEquals(Recovery(3, 1, 2.0), statistics(history(done - 2L)).recovery) // two days and still going
        assertEquals(Recovery(0, 0, null), statistics(history(0L..27L)).recovery)
        // A weekly habit: the next scheduled time is a week later.
        assertEquals(Recovery(1, 1, 1.0), statistics(history(listOf(2L, 16L, 23L), setOf(MONDAY))).recovery)
    }

    @Test
    fun `what changed lists the largest moves first`() {
        val up = history(0L..27L, id = 1)
        val slightlyUp = history((0L..27L) + (28L..41L), id = 2)
        val down = history(28L..55L, id = 3)
        val new = history(0L..5L, age = 5, id = 4)
        val statistics = statistics(slightlyUp, up, down, new)
        assertEquals(listOf(1L, 2L), statistics.improved.map { it.habit.id })
        assertEquals(listOf(3L), statistics.worsened.map { it.habit.id })
        assertEquals(4L, statistics.byHabit.last().habit.id) // too new for a percentage
    }

    private fun typed(type: HabitType, amounts: Map<Long, Double>, target: Double = 2.0, age: Long = 1000) = habitsState(
        listOf(Habit(1, "Read", everyDay, wednesday.minusDays(age), type = type, target = target)),
        amounts.map { (ago, amount) -> Completion(1, wednesday.minusDays(ago), amount, target) },
        emptyList(),
        emptyList(),
        wednesday,
    ).histories.single()

    @Test
    fun `amounts are averaged over scheduled days and an unfinished today is left out`() {
        val history = typed(HabitType.AMOUNT, mapOf(0L to 1.0, 1L to 2.0, 2L to 0.5, 9L to 5.0))
        val totals = AmountTotals(history, wednesday.minusDays(10), wednesday)
        assertEquals(8.5, totals.total, 1e-9)
        assertEquals(0.75, totals.average!!, 1e-9) // 7.5 over ten days
        assertEquals(wednesday.minusDays(9) to 5.0, totals.best)
        assertNull(AmountTotals(history, wednesday.minusDays(5), wednesday).average)
        assertEquals(Share(2, 27, 2.25), statistics(history).trend.recent)
    }

    @Test
    fun `occurrences are counted per period and compared only with a whole one`() {
        val history = typed(HabitType.AVOID, mapOf(5L to 2.0, 27L to 1.0, 28L to 4.0, 60L to 1.0))
        val month = Occurrences(history, Period.WEEKS_4, wednesday, MONDAY)
        assertEquals(3, month.total)
        assertEquals(4, month.before)
        assertEquals(5, month.daysSinceLast)
        assertEquals(7, month.weeks!!.sumOf { it.count }) // whole weeks, so they begin before the period
        assertEquals(3, month.weekdays.values.sum())
        assertEquals(26, month.days.count { it.share == Share(1, 1) })
        assertEquals(listOf(21, 4), month.runs.map { it.length })
        val young = typed(HabitType.AVOID, mapOf(5L to 2.0), age = 40)
        assertNull(Occurrences(young, Period.WEEKS_4, wednesday, MONDAY).before)
        assertEquals(41, Occurrences(young, Period.ALL, wednesday, MONDAY).days.size)
        assertNull(Occurrences(typed(HabitType.AVOID, emptyMap()), Period.YEAR, wednesday, MONDAY).daysSinceLast)
        // It has no place among the shares.
        assertEquals(emptyList<HabitTrend>(), statistics(history).byHabit)
    }

    @Test
    fun `categories are totalled, also for the habits without one`() {
        fun of(id: Long, category: String, done: Iterable<Long>) =
            history(done, id = id).let { it.copy(habit = it.habit.copy(category = category)) }
        val byCategory = statistics(of(1, "Health", 0L..27L), of(2, "Health", emptyList()), of(3, "", 0L..27L)).byCategory
        assertEquals(listOf("" to Share(28, 28), "Health" to Share(28, 55)), byCategory.map { (name, trend) -> name to trend.recent })
        assertEquals(emptyList<Any>(), statistics(of(1, "", 0L..3L)).byCategory)
    }

    @Test
    fun `grid has weeks as columns, across daylight saving and new year`() {
        assertEquals(GridCell(0, 2), gridCell(wednesday, wednesday, MONDAY))
        assertEquals(GridCell(0, 3), gridCell(wednesday, wednesday, SUNDAY))
        assertEquals(GridCell(1, 0), gridCell(LocalDate.of(2026, 12, 28), wednesday, MONDAY))
        assertEquals(GridCell(52, 2), gridCell(wednesday.plusDays(364), wednesday, MONDAY))
    }
}
