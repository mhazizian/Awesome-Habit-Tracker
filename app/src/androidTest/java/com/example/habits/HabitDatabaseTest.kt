package com.example.habits

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Run on an emulator only; see AGENTS.md. */
@RunWith(AndroidJUnit4::class)
class HabitDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "test.db"
    private val date = LocalDate.of(2026, 12, 23)

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test
    fun habitsAndCompletionsSurviveReopening() = runTest {
        val habit = Habit(name = "Read", weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), createdOn = date)
        val first = HabitDatabase.open(context, name)
        val id = first.habitDao().add(habit)
        first.habitDao().markDone(Completion(id, date))
        first.habitDao().markDone(Completion(id, date))
        first.habitDao().markDone(Completion(id, date.minusDays(1)))
        first.habitDao().markNotDone(id, date.minusDays(1))
        first.close()

        val second = HabitDatabase.open(context, name)
        assertEquals(listOf(habit.copy(id = id)), second.habitDao().habits().first())
        assertEquals(listOf(Completion(id, date)), second.habitDao().completions().first())
        second.close()
    }
}
