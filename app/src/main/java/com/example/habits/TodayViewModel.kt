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
    val state: StateFlow<HabitsState?> =
        combine(dao.habits(), dao.completions(), dao.pastSchedules(), dao.skips(), today, ::habitsState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Call when the date may have changed: midnight, a new time zone, or returning to the app. */
    fun refreshDate() {
        today.value = currentDate()
    }

    /** [date] is the day on screen when the user tapped, which may differ from now just after midnight. */
    fun setEntry(habitId: Long, date: LocalDate, entry: DayEntry?) {
        viewModelScope.launch { dao.setEntry(habitId, date, entry) }
    }

    fun reorder(habitIds: List<Long>) {
        viewModelScope.launch { dao.reorder(habitIds) }
    }

    fun addHabit(name: String, weekdays: Set<DayOfWeek>, startDate: LocalDate) {
        viewModelScope.launch {
            dao.addLast(Habit(name = name.trim(), weekdays = weekdays, createdOn = startDate))
        }
    }

    fun editHabit(habit: Habit, name: String, weekdays: Set<DayOfWeek>, startDate: LocalDate) =
        change(habit, habit.copy(name = name.trim(), weekdays = weekdays, createdOn = startDate))

    fun setArchived(habit: Habit, archived: Boolean) = change(habit, habit.copy(archived = archived))

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch { dao.delete(habitId) }
    }

    /** A new schedule applies from today; earlier days keep the old one. */
    private fun change(old: Habit, new: Habit) {
        viewModelScope.launch {
            if (old.activeWeekdays == new.activeWeekdays) {
                dao.update(new)
            } else {
                dao.changeSchedule(new, PastSchedule(old.id, currentDate().minusDays(1), old.activeWeekdays))
            }
        }
    }
}
