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
        val days = DayShares(listOf(history(listOf(0L, 6L)), history(listOf(6L))), wednesday).week(wednesday)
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
    fun `only scheduled days are due and archived days are not`() {
        assertEquals(Share(1, 4), statistics(history(listOf(2L), setOf(MONDAY))).trend.recent)
        val archived = history(emptyList(), archivedOn = wednesday.minusDays(7))
        assertEquals(Share(0, 20), statistics(archived).trend.recent)
        assertEquals(emptyList<HabitTrend>(), statistics(archived).byHabit)
    }

    @Test
    fun `weekday pattern names the weakest day only when it is known`() {
        // Everything but Saturdays: 4 of each day in four weeks is too few, 13 in three months is enough.
        val done = (0L..90L).filter { wednesday.minusDays(it).dayOfWeek != SATURDAY }
        val long = statistics(history(done), period = Period.MONTHS_3).weekdays
        assertEquals(Share(0, 13), long[SATURDAY])
        assertEquals(Share(13, 13), long[WEDNESDAY])
        assertEquals(SATURDAY, weakestWeekday(long))
        assertNull(weakestWeekday(statistics(history(done)).weekdays))
        assertNull(weakestWeekday(statistics(history(0L..90L), period = Period.MONTHS_3).weekdays))
    }

    @Test
    fun `streaks keep their real beginning and skips do not break them`() {
        val history = history((0L..2L) + (4L..5L) + 7L + (20L..40L) + (100L..120L)).let {
            it.copy(skipped = setOf(wednesday.minusDays(6)))
        }
        assertEquals(Streaks(3, 21), history.streaks(wednesday))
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
        val totals = AmountTotals(history, statistics(history), wednesday)
        assertEquals(8.5, totals.total, 1e-9)
        // Two days of this week and the seven of the week before, in which 7.5 was done.
        assertEquals(TrendPoint(LocalDate.of(2026, 12, 21), Share(0, 9, 7.5), merged = true), totals.points.last())
        assertEquals(5.0 / 7, totals.points[totals.points.lastIndex - 1].share!!.fraction, 1e-9)
        assertEquals(Share(2, 27, 2.25), statistics(history).trend.recent)
    }

    @Test
    fun `occurrences are counted per period and compared only with a whole one`() {
        val history = typed(HabitType.AVOID, mapOf(5L to 2.0, 27L to 1.0, 28L to 4.0, 60L to 1.0))
        val month = Occurrences(history, Period.WEEKS_4, wednesday, MONDAY)
        assertEquals(3, month.total)
        assertEquals(4, month.before)
        assertEquals(-1, month.change)
        assertEquals(7, month.points.sumOf { it.count }) // whole weeks, so they begin before the period
        assertEquals(3, month.weekdays.values.sum())
        assertEquals(26, month.days.count { it.share == Share(1, 1) })
        val young = typed(HabitType.AVOID, mapOf(5L to 2.0), age = 40)
        assertNull(Occurrences(young, Period.WEEKS_4, wednesday, MONDAY).before)
        assertEquals(41, Occurrences(young, Period.ALL, wednesday, MONDAY).days.size)
        assertEquals(13, Occurrences(typed(HabitType.AVOID, emptyMap()), Period.YEAR, wednesday, MONDAY).points.size) // months
        // It has no place among the shares.
        assertEquals(emptyList<HabitTrend>(), statistics(history).byHabit)
    }

    @Test
    fun `a trend takes earlier weeks along until it has seven days`() {
        val points = statistics(history(0L..9L)).points
        assertEquals(LocalDate.of(2026, 11, 23), points.first().date)
        // Three days of its own, and the seven before.
        assertEquals(TrendPoint(LocalDate.of(2026, 12, 21), Share(10, 10), merged = true), points.last())
        assertEquals(TrendPoint(LocalDate.of(2026, 12, 14), Share(7, 7)), points[points.lastIndex - 1])
        assertEquals(Share(0, 7), points[points.lastIndex - 2].share)
        // Once a week: seven of them, although six are from before the period or the week.
        assertEquals(Share(1, 7), statistics(history(listOf(2L), setOf(MONDAY))).points.last().share)
        // Nothing was due in the week, or too little is known about the habit.
        val archived = statistics(history(emptyList(), archivedOn = wednesday.minusDays(7))).points
        assertNull(archived.last().share)
        assertNull(statistics(history(0L..3L, age = 3)).points.last().share)
    }

    @Test
    fun `trends have weeks for three months and months for longer`() {
        fun starts(period: Period, age: Long = 1000) = statistics(history(0L..3L, age = age), period = period).points.map { it.date }
        assertEquals(14, starts(Period.MONTHS_3).size)
        assertEquals(LocalDate.of(2025, 12, 1), starts(Period.YEAR).first())
        assertEquals(13, starts(Period.YEAR).size)
        // Everything is not much yet.
        assertEquals(listOf(14, 21).map { LocalDate.of(2026, 12, it) }, starts(Period.ALL, age = 5))
        assertEquals(DayOfWeek.WEDNESDAY, Statistics(listOf(history(0L..3L)), Period.MONTHS_3, wednesday, WEDNESDAY).points.last().date.dayOfWeek)
    }

    @Test
    fun `steps of a checklist are listed with the least checked first`() {
        val steps = listOf(Step(1, "Bed"), Step(2, "Water"))
        val habit = Habit(1, "Morning", everyDay, wednesday.minusDays(9), type = HabitType.CHECKLIST, target = 2.0, steps = steps)
        val completions = (1L..9L).map { ago ->
            val checked = if (ago <= 3) setOf(1L, 2L) else setOf(2L)
            Completion(1, wednesday.minusDays(ago), checked.size.toDouble(), 2.0, checked)
        }
        val history = habitsState(listOf(habit), completions, emptyList(), emptyList(), wednesday).histories.single()
        assertEquals(listOf(steps[0] to Share(3, 9), steps[1] to Share(9, 9)), stepShares(history, wednesday.minusDays(90), wednesday))
    }

    @Test
    fun `an axis ends at a round number`() {
        assertEquals(listOf(1.0, 2.0, 8.0, 10.0, 30.0, 0.5, 100.0), listOf(1.0, 1.2, 7.4, 9.0, 24.5, 0.45, 100.0).map(::roundTop))
    }

    @Test
    fun `grid has weeks as columns, across daylight saving and new year`() {
        assertEquals(GridCell(0, 2), gridCell(wednesday, wednesday, MONDAY))
        assertEquals(GridCell(0, 3), gridCell(wednesday, wednesday, SUNDAY))
        assertEquals(GridCell(1, 0), gridCell(LocalDate.of(2026, 12, 28), wednesday, MONDAY))
        assertEquals(GridCell(52, 2), gridCell(wednesday.plusDays(364), wednesday, MONDAY))
    }
}
