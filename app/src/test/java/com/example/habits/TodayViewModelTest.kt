package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Checks a habit off while the clock crosses midnight, daylight saving changes and time zones. */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    private val toronto = ZoneId.of("America/Toronto")
    private val dispatcher = StandardTestDispatcher()
    private val screen = CoroutineScope(dispatcher)
    private val dao = FakeDao()
    private var zone = toronto
    private var now = at("2026-12-23T12:00")
    private lateinit var viewModel: TodayViewModel

    private val row get() = viewModel.state.value!!.today.scheduled.single()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        screen.cancel()
        Dispatchers.resetMain()
    }

    private fun at(localTime: String) = LocalDateTime.parse(localTime).atZone(zone).toInstant()

    /** Opens the app at [time] and adds a daily habit. */
    private fun start(time: String) {
        now = at(time)
        viewModel = TodayViewModel(dao, dispatcher) { now.atZone(zone).toLocalDate() }
        screen.launch { viewModel.state.collect {} }
        viewModel.addHabit(Habit(name = "  Read ", weekdays = DayOfWeek.entries.toSet(), createdOn = now.atZone(zone).toLocalDate()))
        dispatcher.scheduler.runCurrent()
    }

    private fun refresh() {
        viewModel.refreshDate()
        dispatcher.scheduler.runCurrent()
    }

    private fun check(done: Boolean = true) {
        viewModel.setEntry(row.id, viewModel.state.value!!.date, if (done) DayEntry.Amount(1.0) else null)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `new habit is trimmed and starts today`() {
        start("2026-12-23T12:00")
        val habit = dao.habits.value.single()
        assertEquals("Read", habit.name)
        assertEquals(LocalDate.of(2026, 12, 23), habit.createdOn)
    }

    @Test
    fun `a colour is saved for the category and reaches its other habits`() {
        start("2026-12-23T12:00")
        viewModel.editHabit(history.habit, history.habit.copy(category = " Mind "), HabitColor.BLUE)
        viewModel.addHabit(Habit(name = "Study", weekdays = DayOfWeek.entries.toSet(), createdOn = LocalDate.of(2026, 12, 23), category = "Mind"), HabitColor.TEAL)
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf(CategoryColor("Mind", HabitColor.TEAL)), dao.colors.value)
        assertEquals(listOf(HabitColor.TEAL, HabitColor.TEAL), viewModel.state.value!!.today.scheduled.map { it.color })
    }

    @Test
    fun `check and uncheck`() {
        start("2026-12-23T12:00")
        check()
        assertTrue(row.done)
        assertEquals(1, row.streak)
        check(done = false)
        assertFalse(row.done)
        assertEquals(0, row.streak)
    }

    @Test
    fun `a day is never both done and skipped`() {
        start("2026-12-23T12:00")
        check()
        viewModel.setEntry(row.id, viewModel.state.value!!.date, DayEntry.Skipped)
        dispatcher.scheduler.runCurrent()
        assertEquals(DayEntry.Skipped, row.entry)
        assertTrue(dao.completions.value.isEmpty())
        check()
        assertTrue(row.done)
        assertTrue(dao.skips.value.isEmpty())
    }

    @Test
    fun `new habits go last and the order can be changed`() {
        start("2026-12-23T12:00")
        for (name in listOf("Walk", "Write")) {
            viewModel.addHabit(Habit(name = name, weekdays = DayOfWeek.entries.toSet(), createdOn = LocalDate.of(2026, 12, 23)))
        }
        dispatcher.scheduler.runCurrent()
        fun names() = viewModel.state.value!!.today.scheduled.map { it.name }
        assertEquals(listOf("Read", "Walk", "Write"), names())
        viewModel.reorder(listOf(3, 1, 2))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Write", "Read", "Walk"), names())
        viewModel.addHabit(Habit(name = "Last", weekdays = DayOfWeek.entries.toSet(), createdOn = LocalDate.of(2026, 12, 23)))
        dispatcher.scheduler.runCurrent()
        assertEquals("Last", names().last())
    }

    @Test
    fun `quick taps are all counted and a new target only changes today`() {
        start("2026-12-22T12:00")
        val once = history.habit
        viewModel.editHabit(once, once.copy(type = HabitType.COUNT, target = 2.0))
        dispatcher.scheduler.runCurrent()
        repeat(2) { viewModel.addOne(1, LocalDate.of(2026, 12, 22), 2.0) } // before the screen changes
        dispatcher.scheduler.runCurrent()
        assertTrue(row.done)
        now = at("2026-12-23T12:00")
        refresh()
        repeat(2) { viewModel.addOne(1, LocalDate.of(2026, 12, 23), 2.0) }
        dispatcher.scheduler.runCurrent()
        assertEquals(2, row.streak)
        viewModel.editHabit(history.habit, history.habit.copy(target = 3.0))
        dispatcher.scheduler.runCurrent()
        assertFalse(row.done)
        assertEquals(DayEntry.Amount(2.0, 3.0), row.entry)
        assertEquals(1, row.streak)
        viewModel.setEntry(1, LocalDate.of(2026, 12, 23), DayEntry.Amount(0.0, 3.0)) // zero clears the day
        dispatcher.scheduler.runCurrent()
        assertEquals(null, row.entry)
    }

    @Test
    fun `midnight opens a new day and keeps the streak`() {
        start("2026-12-23T23:59")
        check()
        now = at("2026-12-24T00:01")
        refresh()
        assertFalse(row.done)
        assertEquals(1, row.streak)
        check()
        assertEquals(2, row.streak)
    }

    @Test
    fun `a tap just after midnight counts for the day on screen`() {
        start("2026-12-23T23:59")
        now = at("2026-12-24T00:01")
        check()
        assertEquals(LocalDate.of(2026, 12, 23), dao.completions.value.single().date)
    }

    @Test
    fun `streak survives the 23 hour day`() = checkThreeEvenings("2026-03-07T23:30", "2026-03-08T23:30", "2026-03-09T23:30")

    @Test
    fun `streak survives the 25 hour day`() = checkThreeEvenings("2026-10-31T23:30", "2026-11-01T23:30", "2026-11-02T23:30")

    private fun checkThreeEvenings(first: String, vararg later: String) {
        start(first)
        check()
        for (evening in later) {
            now = at(evening)
            refresh()
            assertFalse(row.done)
            check()
        }
        assertEquals(3, row.streak)
    }

    @Test
    fun `flying east and back west keeps every completion`() {
        start("2026-12-23T20:00")
        check()
        zone = ZoneId.of("Asia/Tehran") // already the 24th there
        refresh()
        assertFalse(row.done)
        check()
        assertEquals(2, row.streak)

        zone = toronto // back to the 23rd: the 24th is not counted yet
        refresh()
        assertTrue(row.done)
        assertEquals(1, row.streak)
        now = at("2026-12-24T09:00")
        refresh()
        assertTrue(row.done)
        assertEquals(2, row.streak)
    }

    private val history get() = viewModel.state.value!!.histories.single()

    private fun edit(days: Set<DayOfWeek>) {
        viewModel.editHabit(history.habit, history.habit.copy(name = "Read", weekdays = days, createdOn = history.habit.createdOn))
        dispatcher.scheduler.runCurrent()
    }

    private fun archive(archived: Boolean) {
        viewModel.setArchived(history.habit, archived)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `changing the days does not touch the past`() {
        start("2026-12-21T12:00") // Monday
        check()
        now = at("2026-12-22T12:00")
        refresh()
        check()
        now = at("2026-12-23T12:00")
        refresh()
        edit(setOf(DayOfWeek.FRIDAY))
        edit(setOf(DayOfWeek.WEDNESDAY)) // a second change on the same day
        assertEquals(2, row.streak)
        assertEquals(listOf(PastSchedule(1, LocalDate.of(2026, 12, 22), DayOfWeek.entries.toSet())), dao.past.value)
    }

    @Test
    fun `archived days do not break the streak`() {
        start("2026-12-21T12:00")
        check()
        now = at("2026-12-22T12:00")
        refresh()
        archive(true)
        assertEquals(1, viewModel.state.value!!.today.archived.size)
        now = at("2026-12-26T12:00")
        refresh()
        archive(false)
        assertEquals(1, row.streak)
        assertEquals(DayMark.NOT_SCHEDULED, history.mark(LocalDate.of(2026, 12, 24)))
        now = at("2026-12-28T12:00") // the 26th and 27th were missed after restoring
        refresh()
        assertEquals(0, row.streak)
    }

    @Test
    fun `an earlier start date turns unmarked days into missed ones`() {
        start("2026-12-23T12:00")
        check()
        viewModel.setEntry(row.id, LocalDate.of(2026, 12, 20), DayEntry.Amount(1.0))
        viewModel.editHabit(history.habit, history.habit.copy(name = "Read", weekdays = history.habit.weekdays, createdOn = LocalDate.of(2026, 12, 19)))
        dispatcher.scheduler.runCurrent()
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(DayMark.NOT_SCHEDULED, history.mark(LocalDate.of(2026, 12, 18)))
        assertEquals(DayMark.OPEN, history.mark(LocalDate.of(2026, 12, 19)))
        assertEquals(Share(2, 5), share(listOf(history), today.minusDays(27), today, today))
        assertTrue(dao.past.value.isEmpty())
    }

    @Test
    fun `a new start date moves an interval only from today on`() {
        val start = LocalDate.of(2026, 12, 10)
        fun marks(from: Int, to: Int) = (from..to).map { history.mark(LocalDate.of(2026, 12, it)) }
        fun move(to: Int) {
            viewModel.editHabit(history.habit, history.habit.copy(createdOn = LocalDate.of(2026, 12, to)))
            dispatcher.scheduler.runCurrent()
        }
        start("2026-12-10T12:00")
        viewModel.editHabit(history.habit, history.habit.copy(pattern = Pattern(Rhythm.INTERVAL, 3)))
        dispatcher.scheduler.runCurrent()
        now = at("2026-12-20T12:00")
        refresh()
        val before = marks(10, 19)
        assertEquals(DayMark.OPEN, before[3])
        move(9)
        assertEquals(before, marks(10, 19))
        assertEquals(listOf(DayMark.OPEN), marks(21, 21)) // the 9th and four times three days
        now = at("2026-12-25T12:00")
        refresh()
        val later = marks(13, 24)
        move(11) // the day missed before it no longer makes the next two late
        assertEquals(listOf(DayMark.NOT_SCHEDULED, DayMark.NOT_SCHEDULED), marks(11, 12))
        assertEquals(later, marks(13, 24))
        assertEquals(DayMark.OPEN, marks(26, 26).single())
        assertTrue(dao.past.value.filter { it.pattern.rhythm == Rhythm.INTERVAL }.all { it.pattern.anchor != null })
        assertEquals(start, dao.past.value.first { it.pattern.rhythm == Rhythm.INTERVAL }.pattern.anchor)
    }

    @Test
    fun `extending an end date does not turn the days since into missed ones`() {
        start("2026-12-20T12:00")
        fun end(on: String?) {
            viewModel.editHabit(history.habit, history.habit.copy(pattern = Pattern(endsOn = on?.let(LocalDate::parse))))
            dispatcher.scheduler.runCurrent()
        }
        end("2026-12-21")
        now = at("2026-12-25T12:00")
        refresh()
        end("2026-12-31")
        fun mark(day: Int) = history.mark(LocalDate.of(2026, 12, day))
        assertEquals(listOf(DayMark.OPEN, DayMark.OPEN, DayMark.NOT_SCHEDULED, DayMark.NOT_SCHEDULED), listOf(20, 21, 22, 24).map(::mark))
        assertEquals(listOf(DayMark.OPEN, DayMark.OPEN, DayMark.NOT_SCHEDULED), listOf(25, 31).map(::mark) + history.mark(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `renaming keeps the schedule and history`() {
        start("2026-12-23T12:00")
        check()
        viewModel.editHabit(history.habit, history.habit.copy(name = " Read more ", weekdays = history.habit.weekdays, createdOn = history.habit.createdOn))
        dispatcher.scheduler.runCurrent()
        assertEquals("Read more", row.name)
        assertTrue(row.done)
        assertTrue(dao.past.value.isEmpty())
    }

    @Test
    fun `a checklist is done once every step is, and new steps only change today`() {
        start("2026-12-22T12:00")
        val steps = listOf(Step(1, "Tidy up"), Step(2, "Teeth"))
        viewModel.editHabit(history.habit, history.habit.copy(type = HabitType.CHECKLIST, steps = steps, target = 2.0))
        dispatcher.scheduler.runCurrent()
        val yesterday = LocalDate.of(2026, 12, 22)
        // Before the screen changes.
        for (step in 1L..2L) viewModel.toggleStep(1, yesterday, step, setOf(1, 2))
        dispatcher.scheduler.runCurrent()
        assertTrue(row.done)
        now = at("2026-12-23T12:00")
        refresh()
        viewModel.setEntry(1, LocalDate.of(2026, 12, 23), row.full)
        dispatcher.scheduler.runCurrent()
        assertEquals(setOf(1L, 2L), row.checkedSteps)
        assertEquals(2, row.streak)
        viewModel.editHabit(history.habit, history.habit.copy(steps = steps.drop(1) + Step(3, "Plan"), target = 2.0))
        dispatcher.scheduler.runCurrent()
        assertEquals(DayEntry.Amount(1.0, 2.0, setOf(2)), row.entry)
        assertEquals(DayMark.DONE, history.mark(yesterday))
        viewModel.toggleStep(1, LocalDate.of(2026, 12, 23), 2, setOf(2, 3))
        dispatcher.scheduler.runCurrent()
        assertEquals(null, row.entry)
    }

    @Test
    fun `ending a pause makes today count again, and a blank note is removed`() {
        start("2026-12-20T12:00")
        val day = { n: Int -> LocalDate.of(2026, 12, n) }
        viewModel.setPause(Pause(day(20)))
        now = at("2026-12-23T12:00")
        refresh()
        assertTrue(viewModel.state.value!!.today.scheduled.isEmpty())
        viewModel.endPause(dao.pauses.value.single())
        viewModel.setNote(1, day(23), " Late ")
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf(Pause(day(20), day(22))), dao.pauses.value)
        assertEquals("Late", row.note)
        viewModel.setNote(1, day(23), " ")
        viewModel.setPause(Pause(day(23)))
        dispatcher.scheduler.runCurrent()
        assertTrue(dao.notes.value.isEmpty())
        viewModel.endPause(Pause(day(23)))
        dispatcher.scheduler.runCurrent()
        assertEquals(1, dao.pauses.value.size)
    }

    private class FakeDao : HabitDao {
        val past = MutableStateFlow(emptyList<PastSchedule>())

        override fun pastSchedules() = past

        override suspend fun update(habit: Habit) =
            habits.update { all -> all.map { if (it.id == habit.id) habit else it } }

        override suspend fun addPastSchedule(schedule: PastSchedule) = past.update { all ->
            if (all.any { it.habitId == schedule.habitId && it.until == schedule.until }) all else all + schedule
        }

        override suspend fun fixPastIntervals(habitId: Long, start: LocalDate) = past.update { all ->
            all.map { if (it.habitId == habitId && it.pattern.rhythm == Rhythm.INTERVAL && it.pattern.anchor == null) it.copy(pattern = it.pattern.copy(anchor = start)) else it }
        }

        override suspend fun delete(habitId: Long) = habits.update { all -> all.filter { it.id != habitId } }

        val habits = MutableStateFlow(emptyList<Habit>())
        val completions = MutableStateFlow(emptyList<Completion>())

        val skips = MutableStateFlow(emptyList<Skip>())
        val colors = MutableStateFlow(emptyList<CategoryColor>())

        override fun categoryColors() = colors

        val reminders = MutableStateFlow(emptyList<Reminder>())
        val notes = MutableStateFlow(emptyList<Note>())
        val pauses = MutableStateFlow(emptyList<Pause>())

        override fun notes() = notes

        override suspend fun setNote(note: Note) {
            deleteNote(note.habitId, note.date)
            notes.update { it + note }
        }

        override suspend fun deleteNote(habitId: Long, date: LocalDate) =
            notes.update { all -> all.filterNot { it.habitId == habitId && it.date == date } }

        override fun pauses() = pauses

        override suspend fun setPause(pause: Pause) = pauses.update { all -> all.filterNot { it.start == pause.start } + pause }

        override suspend fun deletePause(start: LocalDate) = pauses.update { all -> all.filterNot { it.start == start } }

        override fun reminders() = reminders

        override suspend fun addReminders(reminders: List<Reminder>) = this.reminders.update { it + reminders }

        override suspend fun deleteReminders(habitId: Long) = reminders.update { all -> all.filter { it.habitId != habitId } }

        override suspend fun setCategoryColor(color: CategoryColor) =
            colors.update { all -> all.filterNot { it.category == color.category } + color }

        override fun habits() = habits.map { all -> all.sortedBy { it.position } }
        override fun skips() = skips

        override suspend fun nextPosition() = (habits.value.maxOfOrNull { it.position } ?: -1) + 1

        override suspend fun setPosition(habitId: Long, position: Int) =
            habits.update { all -> all.map { if (it.id == habitId) it.copy(position = position) else it } }

        override suspend fun markSkipped(skip: Skip) = skips.update { if (skip in it) it else it + skip }

        override suspend fun markNotSkipped(habitId: Long, date: LocalDate) = skips.update { it - Skip(habitId, date) }

        override fun completions() = completions

        override suspend fun add(habit: Habit): Long {
            val id = habits.value.size + 1L
            habits.update { it + habit.copy(id = id) }
            return id
        }

        override suspend fun markDone(completion: Completion) =
            completions.update { all -> all.filterNot { it.habitId == completion.habitId && it.date == completion.date } + completion }

        override suspend fun completion(habitId: Long, date: LocalDate) =
            completions.value.find { it.habitId == habitId && it.date == date }

        override suspend fun changeTarget(habitId: Long, date: LocalDate, target: Double) = completions.update { all ->
            all.map { if (it.habitId == habitId && it.date == date) it.copy(target = target) else it }
        }

        override suspend fun markNotDone(habitId: Long, date: LocalDate) =
            completions.update { all -> all.filterNot { it.habitId == habitId && it.date == date } }
    }
}
