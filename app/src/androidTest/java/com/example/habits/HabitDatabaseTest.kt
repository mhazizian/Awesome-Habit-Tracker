package com.example.habits

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** These run on the user's phone, so they must never open habits.db. See AGENTS.md. */
@RunWith(AndroidJUnit4::class)
class HabitDatabaseTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val name = "test.db"
    private val date = LocalDate.of(2026, 12, 23)

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        databaseClass = HabitDatabase::class,
        driver = AndroidSQLiteDriver(),
        file = context.getDatabasePath(name),
    )

    @Before
    @After
    fun deleteTestDatabase() {
        context.deleteDatabase(name)
    }

    @Test
    fun everythingSurvivesReopeningAndDeletingRemovesHistory() = runTest {
        val habit = Habit(name = "Read", weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), createdOn = date)
        val first = HabitDatabase.open(context, name)
        val dao = first.habitDao()
        val id = dao.add(habit)
        val otherId = dao.add(habit.copy(name = "Other"))
        dao.markDone(Completion(id, date))
        dao.markDone(Completion(id, date))
        dao.markDone(Completion(id, date.minusDays(1)))
        dao.markNotDone(id, date.minusDays(1))
        dao.markDone(Completion(otherId, date))
        dao.setEntry(id, date.minusDays(2), DayEntry.Amount(1.0))
        dao.setEntry(id, date.minusDays(2), DayEntry.Skipped) // replaces the completion
        dao.setEntry(otherId, date.minusDays(1), DayEntry.Skipped)
        dao.setEntry(otherId, date.minusDays(1), null)
        val changed = habit.copy(id = id, name = "Read more", weekdays = setOf(DayOfWeek.FRIDAY), archived = true)
        val past = PastSchedule(id, date.minusDays(1), habit.weekdays)
        dao.changeSchedule(changed, past, date)
        dao.changeSchedule(changed, past.copy(weekdays = emptySet()), date) // the first one of the day is kept
        dao.addOne(otherId, date.minusDays(5), 3.0)
        dao.addOne(otherId, date.minusDays(5), 3.0)
        dao.changeTarget(otherId, date.minusDays(5), 4.0)
        assertEquals(Completion(otherId, date.minusDays(5), 2.0, 4.0), dao.completion(otherId, date.minusDays(5)))
        dao.setEntry(otherId, date.minusDays(5), DayEntry.Amount(0.0, 4.0)) // zero leaves no row
        first.close()

        val second = HabitDatabase.open(context, name)
        with(second.habitDao()) {
            assertEquals(listOf(changed, habit.copy(id = otherId, name = "Other")), habits().first())
            assertEquals(setOf(Completion(id, date), Completion(otherId, date)), completions().first().toSet())
            assertEquals(listOf(past), pastSchedules().first())
            assertEquals(listOf(Skip(id, date.minusDays(2))), skips().first())
            reorder(listOf(otherId, id))
            assertEquals(listOf(otherId, id), habits().first().map { it.id })
            val lastId = addLast(habit)
            assertEquals(listOf(otherId, id, lastId), habits().first().map { it.id })
            delete(lastId)

            delete(id)
            assertEquals(listOf(otherId), habits().first().map { it.id })
            assertEquals(listOf(Completion(otherId, date)), completions().first())
            assertEquals(emptyList<PastSchedule>(), pastSchedules().first())
            assertEquals(emptyList<Skip>(), skips().first())
        }
        second.close()
    }

    @Test
    fun aNewStartDateDoesNotMovePastIntervals() = runTest {
        val database = HabitDatabase.open(context, name)
        val dao = database.habitDao()
        val habit = Habit(name = "Water", weekdays = emptySet(), createdOn = date)
        val id = dao.add(habit)
        val anchored = Pattern(Rhythm.INTERVAL, 2, anchor = date.minusDays(1))
        fun past(daysAgo: Long, pattern: Pattern) = PastSchedule(id, date.minusDays(daysAgo), emptySet(), pattern)
        dao.addPastSchedule(past(3, Pattern()))
        dao.addPastSchedule(past(2, Pattern(Rhythm.INTERVAL, 2)))
        dao.changeSchedule(habit.copy(id = id), null, date)
        assertEquals(null, dao.pastSchedules().first().single { it.until == date.minusDays(2) }.pattern.anchor)
        dao.changeSchedule(habit.copy(id = id, createdOn = date.minusDays(4)), past(1, anchored), date)
        assertEquals(
            setOf(past(3, Pattern()), past(2, Pattern(Rhythm.INTERVAL, 2, anchor = date)), past(1, anchored)),
            dao.pastSchedules().first().toSet(),
        )
        database.close()
    }

    @Test
    fun importReplacesEverythingOrNothing() = runTest {
        val database = HabitDatabase.open(context, name)
        val dao = database.backupDao()
        val everyDay = DayOfWeek.entries.toSet()
        val old = Backup(
            listOf(Habit(1, "Old", everyDay, date)),
            listOf(Completion(1, date)),
            emptyList(),
            emptyList(),
            listOf(CategoryColor("Gone", HabitColor.RED)),
        )
        dao.replaceAll(old)
        assertEquals(old, dao.read())
        val new = Backup(
            listOf(Habit(1, "New", everyDay, date), Habit(5, "نو", setOf(DayOfWeek.MONDAY), date, archived = true, position = 1, target = 2.5, pattern = Pattern(Rhythm.MONTH_DAYS, monthDays = setOf(1, 31), calendar = HabitCalendar.JALALI, anchor = date))),
            listOf(Completion(5, date, 1.25, 2.5)),
            listOf(Skip(1, date)),
            listOf(PastSchedule(5, date.minusDays(1), everyDay, Pattern(Rhythm.PER_WEEK, 3, endsOn = date))),
            listOf(CategoryColor("Mind", HabitColor.BLUE)),
            listOf(Reminder(1, LocalTime.of(8, 0)), Reminder(1, LocalTime.of(21, 30), setOf(DayOfWeek.FRIDAY))),
            listOf(Note(1, date, "یک \"note\"")),
            listOf(Pause(date, date.plusDays(3)), Pause(date.plusDays(9))),
        )
        // Through the file, because Android has its own JSON library.
        dao.replaceAll(parseBackup(new.toJson(date)))
        assertEquals(new, dao.read())
        // A day of a habit that does not exist: nothing may change.
        val broken = runCatching { dao.replaceAll(old.copy(completions = listOf(Completion(99, date)))) }
        assertEquals(true, broken.isFailure)
        assertEquals(new, dao.read())
        database.close()
    }

    @Test
    fun version1KeepsHabitsAndCompletions() = runTest {
        val old = helper.createDatabase(1)
        old.execSQL("INSERT INTO habits (id, name, weekdays, createdOn) VALUES (7, 'Read', 127, '2026-12-01')")
        old.execSQL("INSERT INTO completions (habitId, date) VALUES (7, '2026-12-22'), (7, '2026-12-23')")
        old.close()
        helper.runMigrationsAndValidate(2, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        with(database.habitDao()) {
            assertEquals(
                listOf(Habit(7, "Read", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1), archived = false)),
                habits().first(),
            )
            assertEquals(
                setOf(Completion(7, date), Completion(7, date.minusDays(1))),
                completions().first().toSet(),
            )
            assertEquals(emptyList<PastSchedule>(), pastSchedules().first())
        }
        database.close()
    }

    @Test
    fun version2KeepsEverythingAndTheOrder() = runTest {
        val old = helper.createDatabase(2)
        old.execSQL(
            "INSERT INTO habits (id, name, weekdays, createdOn, archived) VALUES " +
                "(9, 'Walk', 1, '2026-12-02', 1), (7, 'Read', 127, '2026-12-01', 0)",
        )
        old.execSQL("INSERT INTO completions (habitId, date) VALUES (7, '2026-12-22'), (9, '2026-12-21')")
        old.execSQL("INSERT INTO past_schedules (habitId, until, weekdays) VALUES (9, '2026-12-22', 1)")
        old.close()
        helper.runMigrationsAndValidate(3, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        with(database.habitDao()) {
            assertEquals(
                listOf(
                    Habit(7, "Read", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1)),
                    Habit(9, "Walk", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 2), archived = true),
                ),
                habits().first(),
            )
            assertEquals(
                setOf(Completion(7, date.minusDays(1)), Completion(9, date.minusDays(2))),
                completions().first().toSet(),
            )
            assertEquals(
                listOf(PastSchedule(9, date.minusDays(1), setOf(DayOfWeek.MONDAY))),
                pastSchedules().first(),
            )
            assertEquals(emptyList<Skip>(), skips().first())
            setEntry(7, date, DayEntry.Skipped)
            assertEquals(listOf(Skip(7, date)), skips().first())
        }
        database.close()
    }

    @Test
    fun version3KeepsEverythingAndDoneDaysStayDone() = runTest {
        val old = helper.createDatabase(3)
        old.execSQL(
            "INSERT INTO habits (id, name, weekdays, createdOn, archived, position) VALUES " +
                "(7, 'Read', 127, '2026-12-01', 0, 1), (9, 'Walk', 1, '2026-12-02', 1, 0)",
        )
        old.execSQL("INSERT INTO completions (habitId, date) VALUES (7, '2026-12-22')")
        old.execSQL("INSERT INTO skips (habitId, date) VALUES (7, '2026-12-21')")
        old.execSQL("INSERT INTO past_schedules (habitId, until, weekdays) VALUES (9, '2026-12-22', 1)")
        old.close()
        helper.runMigrationsAndValidate(4, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        with(database.habitDao()) {
            val read = Habit(7, "Read", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1), position = 1)
            assertEquals(
                listOf(Habit(9, "Walk", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 2), archived = true), read),
                habits().first(),
            )
            assertEquals(listOf(Completion(7, date.minusDays(1), amount = 1.0, target = 1.0)), completions().first())
            assertEquals(listOf(Skip(7, date.minusDays(2))), skips().first())
            assertEquals(listOf(PastSchedule(9, date.minusDays(1), setOf(DayOfWeek.MONDAY))), pastSchedules().first())
            val water = read.copy(
                type = HabitType.COUNT, target = 2.5, unit = "l", category = "Health",
            )
            update(water)
            assertEquals(water, habits().first().last())
        }
        database.close()
    }

    @Test
    fun version4MovesColorsToCategoriesAndKeepsHistory() = runTest {
        val old = helper.createDatabase(4)
        old.execSQL(
            "INSERT INTO habits (id, name, weekdays, createdOn, archived, position, type, target, unit, color, category) VALUES " +
                "(7, 'Read', 127, '2026-12-01', 0, 1, 'AMOUNT', 2.5, 'pages', 'BLUE', 'Mind'), " +
                "(8, 'Study', 127, '2026-12-01', 0, 0, 'ONCE', 1, '', 'SAFFRON', 'Mind'), " +
                "(9, 'Walk', 1, '2026-12-02', 1, 2, 'ONCE', 1, '', 'RED', '')",
        )
        old.execSQL("INSERT INTO completions (habitId, date, amount, target) VALUES (7, '2026-12-22', 1.5, 2.5)")
        old.execSQL("INSERT INTO skips (habitId, date) VALUES (8, '2026-12-21')")
        old.execSQL("INSERT INTO past_schedules (habitId, until, weekdays) VALUES (9, '2026-12-22', 1)")
        old.close()
        helper.runMigrationsAndValidate(5, listOf(MIGRATION_4_5)).close()

        val database = HabitDatabase.open(context, name)
        with(database.habitDao()) {
            val start = LocalDate.of(2026, 12, 1)
            val everyDay = DayOfWeek.entries.toSet()
            assertEquals(
                listOf(
                    Habit(8, "Study", everyDay, start, category = "Mind"),
                    Habit(7, "Read", everyDay, start, false, 1, HabitType.AMOUNT, 2.5, "pages", "Mind"),
                    Habit(9, "Walk", setOf(DayOfWeek.MONDAY), start.plusDays(1), archived = true, position = 2),
                ),
                habits().first(),
            )
            assertEquals(listOf(CategoryColor("Mind", HabitColor.BLUE)), categoryColors().first())
            assertEquals(listOf(Completion(7, date.minusDays(1), 1.5, 2.5)), completions().first())
            assertEquals(listOf(Skip(8, date.minusDays(2))), skips().first())
            assertEquals(listOf(PastSchedule(9, date.minusDays(1), setOf(DayOfWeek.MONDAY))), pastSchedules().first())
            setCategoryColor(CategoryColor("Mind", HabitColor.TEAL))
            assertEquals(listOf(CategoryColor("Mind", HabitColor.TEAL)), categoryColors().first())
            // Deleting must still remove the history, and new habits must not reuse an old number.
            delete(7)
            assertEquals(emptyList<Completion>(), completions().first())
            assertEquals(10L, addLast(Habit(name = "New", weekdays = everyDay, createdOn = start)))
        }
        database.close()
    }

    @Test
    fun version5KeepsSchedules() = runTest {
        val old = helper.createDatabase(5)
        old.execSQL(
            "INSERT INTO habits (id, name, weekdays, createdOn, archived, position, type, target, unit, category) VALUES " +
                "(7, 'Read', 5, '2026-12-01', 0, 1, 'AMOUNT', 2.5, 'pages', 'Mind')",
        )
        old.execSQL("INSERT INTO completions (habitId, date, amount, target) VALUES (7, '2026-12-22', 1.5, 2.5)")
        old.execSQL("INSERT INTO skips (habitId, date) VALUES (7, '2026-12-21')")
        old.execSQL("INSERT INTO past_schedules (habitId, until, weekdays) VALUES (7, '2026-12-20', 127)")
        old.execSQL("INSERT INTO category_colors (category, color) VALUES ('Mind', 'BLUE')")
        old.close()
        helper.runMigrationsAndValidate(6, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        assertEquals(
            Backup(
                listOf(Habit(7, "Read", days, LocalDate.of(2026, 12, 1), false, 1, HabitType.AMOUNT, 2.5, "pages", "Mind")),
                listOf(Completion(7, date.minusDays(1), 1.5, 2.5)),
                listOf(Skip(7, date.minusDays(2))),
                listOf(PastSchedule(7, date.minusDays(3), DayOfWeek.entries.toSet())),
                listOf(CategoryColor("Mind", HabitColor.BLUE)),
            ),
            database.backupDao().read(),
        )
        database.close()
    }

    @Test
    fun version6KeepsEverythingAndTakesReminders() = runTest {
        val old = helper.createDatabase(6)
        old.execSQL(
            "INSERT INTO habits (id, name, weekdays, createdOn, rhythm, times, endsOn) VALUES " +
                "(7, 'Swim', 127, '2026-12-01', 'PER_WEEK', 3, '2027-01-31')",
        )
        old.execSQL("INSERT INTO completions (habitId, date) VALUES (7, '2026-12-22')")
        old.execSQL("INSERT INTO skips (habitId, date) VALUES (7, '2026-12-21')")
        old.execSQL("INSERT INTO past_schedules (habitId, until, weekdays, rhythm, times) VALUES (7, '2026-12-20', 127, 'INTERVAL', 2)")
        old.close()
        helper.runMigrationsAndValidate(7, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        val everyDay = DayOfWeek.entries.toSet()
        val pattern = Pattern(Rhythm.PER_WEEK, 3, endsOn = LocalDate.of(2027, 1, 31))
        val expected = Backup(
            listOf(Habit(7, "Swim", everyDay, LocalDate.of(2026, 12, 1), pattern = pattern)),
            listOf(Completion(7, date.minusDays(1))),
            listOf(Skip(7, date.minusDays(2))),
            listOf(PastSchedule(7, date.minusDays(3), everyDay, Pattern(Rhythm.INTERVAL, 2))),
            emptyList(),
        )
        assertEquals(expected, database.backupDao().read())
        val dao = database.habitDao()
        dao.setReminders(7, listOf(Reminder(0, LocalTime.of(8, 0))))
        val evening = Reminder(7, LocalTime.of(20, 0), setOf(DayOfWeek.MONDAY))
        dao.setReminders(7, listOf(evening))
        assertEquals(listOf(evening), dao.reminders().first())
        dao.delete(7)
        assertEquals(emptyList<Reminder>(), dao.reminders().first())
        database.close()
    }

    @Test
    fun version7KeepsEverythingAndTakesStepsNotesAndPauses() = runTest {
        val old = helper.createDatabase(7)
        old.execSQL("INSERT INTO habits (id, name, weekdays, createdOn, type, target) VALUES (7, 'Read', 127, '2026-12-01', 'COUNT', 3)")
        old.execSQL("INSERT INTO completions (habitId, date, amount, target) VALUES (7, '2026-12-22', 2, 3)")
        old.execSQL("INSERT INTO skips (habitId, date) VALUES (7, '2026-12-21')")
        old.execSQL("INSERT INTO reminders (habitId, time, weekdays) VALUES (7, '08:30', 127)")
        old.close()
        helper.runMigrationsAndValidate(8, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        val dao = database.habitDao()
        val read = Habit(7, "Read", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1), type = HabitType.COUNT, target = 3.0)
        assertEquals(
            Backup(
                listOf(read), listOf(Completion(7, date.minusDays(1), 2.0, 3.0)), listOf(Skip(7, date.minusDays(2))),
                emptyList(), emptyList(), listOf(Reminder(7, LocalTime.of(8, 30))),
            ),
            database.backupDao().read(),
        )
        val list = Habit(name = "Morning", weekdays = DayOfWeek.entries.toSet(), createdOn = date, type = HabitType.CHECKLIST, target = 2.0, steps = listOf(Step(40, "چای"), Step(2, "b, \"c\"")), goal = 12.5, goalPeriod = GoalPeriod.WEEK)
        val id = dao.addLast(list)
        assertEquals(list.copy(id = id, position = 1), dao.habits().first().last())
        val all = setOf(40L, 2L)
        dao.setEntry(id, date, DayEntry.Skipped)
        dao.toggleStep(id, date, 40, all)
        dao.toggleStep(id, date, 2, all)
        assertEquals(Completion(id, date, 2.0, 2.0, all), dao.completion(id, date))
        assertEquals(1, dao.skips().first().size)
        dao.changeSteps(id, date, setOf(2, 41))
        assertEquals(Completion(id, date, 1.0, 2.0, setOf(2)), dao.completion(id, date))
        dao.toggleStep(id, date, 2, setOf(2, 41))
        assertEquals(null, dao.completion(id, date))
        dao.addAmount(7, date.minusDays(1), 0.5, 3.0)
        assertEquals(2.5, dao.completion(7, date.minusDays(1))?.amount)
        dao.setNote(Note(id, date, "a"))
        dao.setNote(Note(id, date, "b"))
        assertEquals(listOf(Note(id, date, "b")), dao.notes().first())
        dao.setPause(Pause(date))
        dao.setPause(Pause(date, date.plusDays(1)))
        assertEquals(listOf(Pause(date, date.plusDays(1))), dao.pauses().first())
        dao.deletePause(date)
        dao.delete(id)
        assertEquals(emptyList<Note>(), dao.notes().first())
        assertEquals(emptyList<Pause>(), dao.pauses().first())
        database.close()
    }

    @Test
    fun version8KeepsEverythingAndTakesLimits() = runTest {
        val old = helper.createDatabase(8)
        old.execSQL("INSERT INTO habits (id, name, weekdays, createdOn, type, goal, goalPeriod) VALUES (7, 'Sweets', 127, '2026-12-01', 'AVOID', 0, 'WEEK')")
        old.execSQL("INSERT INTO completions (habitId, date, amount) VALUES (7, '2026-12-22', 2)")
        old.execSQL("INSERT INTO notes (habitId, date, text) VALUES (7, '2026-12-22', 'party')")
        old.execSQL("INSERT INTO pauses (start) VALUES ('2026-12-10')")
        old.close()
        helper.runMigrationsAndValidate(9, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        val sweets = Habit(7, "Sweets", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1), type = HabitType.AVOID, goalPeriod = GoalPeriod.WEEK)
        assertEquals(
            Backup(
                listOf(sweets), listOf(Completion(7, date.minusDays(1), 2.0)), emptyList(), emptyList(), emptyList(),
                notes = listOf(Note(7, date.minusDays(1), "party")), pauses = listOf(Pause(LocalDate.of(2026, 12, 10))),
            ),
            database.backupDao().read(),
        )
        val limited = sweets.copy(maxTimes = 3, limitPeriod = LimitPeriod.MONTH)
        database.habitDao().update(limited)
        assertEquals(listOf(limited), database.habitDao().habits().first())
        database.close()
    }

    @Test
    fun version9KeepsEverythingAndTakesDescriptions() = runTest {
        val old = helper.createDatabase(9)
        old.execSQL("INSERT INTO habits (id, name, weekdays, createdOn, type, maxTimes, limitPeriod) VALUES (7, 'Sweets', 127, '2026-12-01', 'AVOID', 3, 'MONTH')")
        old.execSQL("INSERT INTO completions (habitId, date, amount) VALUES (7, '2026-12-22', 2)")
        old.close()
        helper.runMigrationsAndValidate(10, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        val sweets = Habit(
            7, "Sweets", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1), type = HabitType.AVOID, maxTimes = 3, limitPeriod = LimitPeriod.MONTH,
        )
        assertEquals(
            Backup(listOf(sweets), listOf(Completion(7, date.minusDays(1), 2.0)), emptyList(), emptyList(), emptyList()),
            database.backupDao().read(),
        )
        val described = sweets.copy(description = "Fruit instead")
        database.habitDao().update(described)
        assertEquals(listOf(described), database.habitDao().habits().first())
        database.close()
    }

    @Test
    fun version10KeepsEverythingAndTakesTimesOfDay() = runTest {
        val old = helper.createDatabase(10)
        old.execSQL("INSERT INTO habits (id, name, weekdays, createdOn, description) VALUES (7, 'Walk', 127, '2026-12-01', 'In the park')")
        old.execSQL("INSERT INTO completions (habitId, date) VALUES (7, '2026-12-22')")
        old.close()
        helper.runMigrationsAndValidate(11, emptyList()).close()

        val database = HabitDatabase.open(context, name)
        val walk = Habit(7, "Walk", DayOfWeek.entries.toSet(), LocalDate.of(2026, 12, 1), description = "In the park")
        assertEquals(
            Backup(listOf(walk), listOf(Completion(7, date.minusDays(1))), emptyList(), emptyList(), emptyList()),
            database.backupDao().read(),
        )
        database.habitDao().update(walk.copy(dayPart = DayPart.MORNING))
        assertEquals(DayPart.MORNING, database.habitDao().habits().first().single().dayPart)
        database.close()
    }
}
