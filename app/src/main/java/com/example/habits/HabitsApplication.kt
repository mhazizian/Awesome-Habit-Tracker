package com.example.habits

import android.app.Application
import androidx.glance.appwidget.updateAll
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

open class HabitsApplication : Application() {
    val database by lazy { HabitDatabase.open(this) }
    val settings by lazy { AppSettingsStore(this) }
    val homeOptions by lazy { HomeOptionsStore(this) }

    val timer by lazy { HabitTimerStore(this) }

    /** For work that belongs to no screen. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val updates by lazy { UpdateStore(this, scope) }

    private val today by lazy { MutableStateFlow(LocalDate.now()) }

    /** For reminders and widgets, which also work while no screen is open. */
    val states: Flow<HabitsState> by lazy { habitsStates(database.habitDao(), settings.state, today, ::phoneLocale).flowOn(Dispatchers.Default) }

    private val scheduler by lazy { ReminderScheduler(this) }
    private val watching = AtomicBoolean()

    /**
     * Keeps the next alarm and the widgets in step with every change, as long as the app runs.
     * Not called when the process starts, because the database tests must never open the real database.
     */
    fun watch() {
        today.value = LocalDate.now()
        if (watching.getAndSet(true)) return
        scope.launch {
            combine(states, settings.state, homeOptions.state) { state, _, _ -> state }.conflate().collect {
                refresh(it)
                // Quick taps are handled together.
                delay(300)
            }
        }
    }

    /** What is stored now, for the day that it is now. */
    suspend fun currentState(): HabitsState {
        today.value = LocalDate.now()
        return states.first()
    }

    /** Must be followed by [refresh]. */
    suspend fun snooze(habitId: Long, date: LocalDate) = scheduler.snooze(habitId, date)

    /** Shows reminders that are due, plans the next one, and brings the widgets up to date. */
    suspend fun refresh(state: HabitsState) {
        scheduler.sync(state, settings.state.value.summaryAt)
        TodayWidget().updateAll(this)
        WeekWidget().updateAll(this)
    }
}
