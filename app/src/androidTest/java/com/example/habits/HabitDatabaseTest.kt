package com.example.habits

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.DayOfWeek
import java.time.LocalDate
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
        val changed = habit.copy(id = id, name = "Read more", weekdays = setOf(DayOfWeek.FRIDAY), archived = true)
        val past = PastSchedule(id, date.minusDays(1), habit.weekdays)
        dao.changeSchedule(changed, past)
        dao.changeSchedule(changed, past.copy(weekdays = emptySet())) // the first one of the day is kept
        first.close()

        val second = HabitDatabase.open(context, name)
        with(second.habitDao()) {
            assertEquals(listOf(changed, habit.copy(id = otherId, name = "Other")), habits().first())
            assertEquals(setOf(Completion(id, date), Completion(otherId, date)), completions().first().toSet())
            assertEquals(listOf(past), pastSchedules().first())

            delete(id)
            assertEquals(listOf(otherId), habits().first().map { it.id })
            assertEquals(listOf(Completion(otherId, date)), completions().first())
            assertEquals(emptyList<PastSchedule>(), pastSchedules().first())
        }
        second.close()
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
}
