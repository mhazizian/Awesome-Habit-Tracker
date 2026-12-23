package com.example.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TodayViewModel(
    private val dao: HabitDao,
    private val currentDate: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val today = MutableStateFlow(currentDate())

    /** Null until the saved habits have been read. */
    val state: StateFlow<TodayState?> = combine(dao.habits(), dao.completions(), today, ::todayState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Call when the date may have changed: midnight, a new time zone, or returning to the app. */
    fun refreshDate() {
        today.value = currentDate()
    }

    /** [date] is the day on screen when the user tapped, which may differ from now just after midnight. */
    fun setDone(habitId: Long, date: LocalDate, done: Boolean) {
        viewModelScope.launch {
            if (done) dao.markDone(Completion(habitId, date)) else dao.markNotDone(habitId, date)
        }
    }

    fun addHabit(name: String, weekdays: Set<DayOfWeek>) {
        viewModelScope.launch {
            dao.add(Habit(name = name.trim(), weekdays = weekdays, createdOn = currentDate()))
        }
    }
}
