package com.example.habits

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.text.Collator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class HabitOrder {
    OWN, NAME;

    companion object {
        /** Up to version 1.1 there was also UNFINISHED_FIRST, which is [HomeOptions.finishedLast] now. */
        fun of(name: String?) = if (name == "UNFINISHED_FIRST") OWN else entries.find { it.name == name }
    }
}

/** How the Today screen lists the habits. */
data class HomeOptions(
    val order: HabitOrder = HabitOrder.OWN,
    /** Finished habits go below those that are still open. */
    val finishedLast: Boolean = true,
    /** Habits for the morning, afternoon and evening are apart, once there are any. */
    val byTime: Boolean = true,
    val hideFinished: Boolean = false,
    val onlyDue: Boolean = false,
    val compact: Boolean = false,
    /** The week chart, which was seven squares once. The name is stored, also in exported files. */
    val showSquares: Boolean = true,
    val showMosaic: Boolean = true,
    /** Only this category, or null for all habits. */
    val category: String? = null,
) {
    /**
     * [rows] in their order, in groups with their time of day, or in a single one with null.
     * With [finishedLast], the finished ones of every time of day come last, together in a group with null.
     */
    fun groups(rows: List<HabitRow>, finished: (HabitRow) -> Boolean = HabitRow::finished): List<Pair<DayPart?, List<HabitRow>>> {
        val (done, open) = ordered(rows).partition { finishedLast && finished(it) }
        val parts = if (!byTime || rows.all { it.dayPart == DayPart.ANY }) listOf(null to open)
        else DayPart.entries.map { part -> part to open.filter { it.dayPart == part } }
            // Habits to avoid are never finished, and would hold a group up all day.
            .sortedBy { (_, habits) -> finishedLast && habits.all { it.type == HabitType.AVOID } }
        return (parts + (null to done)).filter { it.second.isNotEmpty() }
    }

    /** The same without the groups. */
    fun sort(rows: List<HabitRow>, finished: (HabitRow) -> Boolean = HabitRow::finished): List<HabitRow> = groups(rows, finished).flatMap { it.second }

    /** [rows] come in the user's own order. */
    private fun ordered(rows: List<HabitRow>): List<HabitRow> = when (order) {
        HabitOrder.OWN -> rows
        HabitOrder.NAME -> rows.sortedWith(compareBy(Collator.getInstance()) { it.name })
    }

    /** Skipped habits are finished too: there is nothing left to do for them. */
    fun shows(row: HabitRow, finished: (HabitRow) -> Boolean = HabitRow::finished) = !hideFinished || !finished(row)
}

/** Remembers the options on this phone. There must be only one, so that everything sees a change. */
class HomeOptionsStore(context: Context) {
    private val preferences = context.getSharedPreferences("home", Context.MODE_PRIVATE)

    private val current = MutableStateFlow(load())
    val state: StateFlow<HomeOptions> = current.asStateFlow()

    private fun load(): HomeOptions {
        val default = HomeOptions()
        return HomeOptions(
            order = HabitOrder.of(preferences.getString("order", null)) ?: default.order,
            finishedLast = preferences.getBoolean("finishedLast", default.finishedLast),
            byTime = preferences.getBoolean("byTime", default.byTime),
            hideFinished = preferences.getBoolean("hideFinished", default.hideFinished),
            onlyDue = preferences.getBoolean("onlyDue", default.onlyDue),
            compact = preferences.getBoolean("compact", default.compact),
            showSquares = preferences.getBoolean("showSquares", default.showSquares),
            showMosaic = preferences.getBoolean("showMosaic", default.showMosaic),
            category = preferences.getString("category", default.category),
        )
    }

    fun save(options: HomeOptions) {
        current.value = options
        preferences.edit { write(options) }
    }

    private fun SharedPreferences.Editor.write(options: HomeOptions) {
        putString("order", options.order.name)
        putBoolean("finishedLast", options.finishedLast)
        putBoolean("byTime", options.byTime)
        putBoolean("hideFinished", options.hideFinished)
        putBoolean("onlyDue", options.onlyDue)
        putBoolean("compact", options.compact)
        putBoolean("showSquares", options.showSquares)
        putBoolean("showMosaic", options.showMosaic)
        putString("category", options.category)
    }
}
