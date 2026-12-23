package com.example.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TodayViewModel(
    private val dao: HabitDao,
    /** The streaks of all habits are worked out here, and not on the thread that draws the screen. */
    private val background: CoroutineDispatcher = Dispatchers.Default,
    settings: Flow<AppSettings> = flowOf(AppSettings()),
    private val currentDate: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val today = MutableStateFlow(currentDate())

    /** Null until the saved habits have been read. */
    val state: StateFlow<HabitsState?> =
        combine(
            dao.habits().combine(dao.categoryColors(), ::Pair),
            dao.completions(),
            dao.pastSchedules(),
            dao.skips(),
            today.combine(settings, ::Pair),
        ) { (habits, colors), completions, pastSchedules, skips, (today, settings) ->
            val weekStart = settings.weekStart ?: phoneFirstDayOfWeek(Locale.getDefault())
            habitsState(habits, completions, pastSchedules, skips, today, colors, weekStart, settings.calendar).also { it.prepare() }
        }.flowOn(background).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Call when the date may have changed: midnight, a new time zone, or returning to the app. */
    fun refreshDate() {
        today.value = currentDate()
    }

    /** [date] is the day on screen when the user tapped, which may differ from now just after midnight. */
    fun setEntry(habitId: Long, date: LocalDate, entry: DayEntry?) {
        viewModelScope.launch { dao.setEntry(habitId, date, entry) }
    }

    fun addOne(habitId: Long, date: LocalDate, target: Double) {
        viewModelScope.launch { dao.addOne(habitId, date, target) }
    }

    fun reorder(habitIds: List<Long>) {
        viewModelScope.launch { dao.reorder(habitIds) }
    }

    /** [color] is for the habit's category, so it also applies to the other habits in it. */
    fun addHabit(habit: Habit, color: HabitColor? = null) {
        viewModelScope.launch {
            saveColor(habit, color)
            dao.addLast(habit.trimmed())
        }
    }

    fun editHabit(old: Habit, new: Habit, color: HabitColor? = null) {
        viewModelScope.launch {
            saveColor(new, color)
            change(old, new.trimmed())
        }
    }

    private suspend fun saveColor(habit: Habit, color: HabitColor?) {
        val category = habit.trimmed().category
        if (color != null && category.isNotEmpty()) dao.setCategoryColor(CategoryColor(category, color))
    }

    private fun Habit.trimmed() = copy(name = name.trim(), unit = unit.trim(), category = category.trim())

    fun setArchived(habit: Habit, archived: Boolean) {
        viewModelScope.launch { change(habit, habit.copy(archived = archived)) }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch { dao.delete(habitId) }
    }

    /** A new schedule or target applies from today; earlier days keep the old one. */
    private suspend fun change(old: Habit, new: Habit) {
        val replaced = old.activeSchedule
        if (replaced == new.activeSchedule) {
            dao.update(new)
        } else {
            dao.changeSchedule(new, PastSchedule(old.id, currentDate().minusDays(1), replaced.weekdays, replaced.pattern))
        }
        if (old.target != new.target) dao.changeTarget(old.id, currentDate(), new.target)
    }
}
