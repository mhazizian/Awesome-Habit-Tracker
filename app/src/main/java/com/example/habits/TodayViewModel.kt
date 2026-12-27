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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything that is stored, worked out anew after every change. */
fun habitsStates(dao: HabitDao, settings: Flow<AppSettings>, today: Flow<LocalDate>, phoneLocale: () -> Locale): Flow<HabitsState> = combine(
    combine(dao.habits(), dao.categoryColors(), dao.reminders(), dao.notes(), dao.pauses(), ::Stored),
    dao.completions(),
    dao.pastSchedules(),
    dao.skips(),
    today.combine(settings, ::Pair),
) { stored, completions, pastSchedules, skips, (today, settings) ->
    val weekStart = settings.weekStart ?: phoneFirstDayOfWeek(phoneLocale())
    with(stored) {
        habitsState(habits, completions, pastSchedules, skips, today, colors, weekStart, settings.calendar, reminders, notes, pauses)
    }
}

/** Flows can only be combined five at a time. */
private class Stored(
    val habits: List<Habit>,
    val colors: List<CategoryColor>,
    val reminders: List<Reminder>,
    val notes: List<Note>,
    val pauses: List<Pause>,
)

class TodayViewModel(
    private val dao: HabitDao,
    /** The streaks of all habits are worked out here, and not on the thread that draws the screen. */
    private val background: CoroutineDispatcher = Dispatchers.Default,
    settings: Flow<AppSettings> = flowOf(AppSettings()),
    phoneLocale: () -> Locale = Locale::getDefault,
    private val currentDate: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val today = MutableStateFlow(currentDate())

    /** Null until the saved habits have been read. */
    val state: StateFlow<HabitsState?> =
        habitsStates(dao, settings, today, phoneLocale).onEach { it.prepare() }.flowOn(background).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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

    fun toggleStep(habitId: Long, date: LocalDate, step: Long, all: Set<Long>) {
        viewModelScope.launch { dao.toggleStep(habitId, date, step, all) }
    }

    /** Blank text removes the note. */
    fun setNote(habitId: Long, date: LocalDate, text: String) {
        viewModelScope.launch { if (text.isBlank()) dao.deleteNote(habitId, date) else dao.setNote(Note(habitId, date, text.trim())) }
    }

    fun setPause(pause: Pause) {
        viewModelScope.launch { dao.setPause(pause) }
    }

    fun deletePause(pause: Pause) {
        viewModelScope.launch { dao.deletePause(pause.start) }
    }

    /** Today counts again. A pause that only began today leaves nothing behind. */
    fun endPause(pause: Pause) {
        val yesterday = currentDate().minusDays(1)
        if (pause.start > yesterday) deletePause(pause) else setPause(pause.copy(end = yesterday))
    }

    fun reorder(habitIds: List<Long>) {
        viewModelScope.launch { dao.reorder(habitIds) }
    }

    /** [color] is for the habit's category, so it also applies to the other habits in it. */
    fun addHabit(habit: Habit, color: HabitColor? = null, reminders: List<Reminder> = emptyList()) {
        viewModelScope.launch {
            saveColor(habit, color)
            val id = dao.addLast(habit.trimmed())
            if (reminders.isNotEmpty()) dao.setReminders(id, reminders)
        }
    }

    /** Null [reminders] stay as they are. */
    fun editHabit(old: Habit, new: Habit, color: HabitColor? = null, reminders: List<Reminder>? = null) {
        viewModelScope.launch {
            saveColor(new, color)
            change(old, new.trimmed())
            if (reminders != null) dao.setReminders(old.id, reminders)
        }
    }

    private suspend fun saveColor(habit: Habit, color: HabitColor?) {
        val category = habit.trimmed().category
        if (color != null && category.isNotEmpty()) dao.setCategoryColor(CategoryColor(category, color))
    }

    private fun Habit.trimmed() = copy(name = name.trim(), unit = unit.trim(), category = category.trim(), description = description.trim())

    fun setArchived(habit: Habit, archived: Boolean) {
        viewModelScope.launch { change(habit, habit.copy(archived = archived)) }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch { dao.delete(habitId) }
    }

    /** A new schedule or target applies from today; earlier days keep the old one. */
    private suspend fun change(old: Habit, edited: Habit) {
        val yesterday = currentDate().minusDays(1)
        // An interval is counted from a new start date, but only from today on.
        val moved = old.createdOn != edited.createdOn && old.pattern.rhythm == Rhythm.INTERVAL && old.schedule.sameDays(edited.schedule)
        val new = if (moved) edited.copy(pattern = edited.pattern.copy(anchor = null)) else edited
        val replaced = old.activeSchedule.fixed(old.createdOn)
        val same = old.activeSchedule == new.activeSchedule && !(moved && !old.archived && old.createdOn <= yesterday)
        dao.changeSchedule(new, if (same) null else PastSchedule(old.id, yesterday, replaced.weekdays, replaced.pattern), old.createdOn)
        if (new.type == HabitType.CHECKLIST) {
            val ids = new.steps.map { it.id }.toSet()
            if (ids != old.steps.map { it.id }.toSet()) dao.changeSteps(old.id, currentDate(), ids)
        } else if (old.target != new.target) {
            dao.changeTarget(old.id, currentDate(), new.target)
        }
    }
}
