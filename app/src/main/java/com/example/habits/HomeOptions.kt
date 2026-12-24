package com.example.habits

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.text.Collator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class HabitOrder { OWN, NAME, UNFINISHED_FIRST }

/** How the Today screen lists the habits. */
data class HomeOptions(
    val order: HabitOrder = HabitOrder.OWN,
    val hideFinished: Boolean = false,
    val onlyDue: Boolean = false,
    val compact: Boolean = false,
    /** The week chart, which was seven squares once. The name is stored, also in exported files. */
    val showSquares: Boolean = true,
    /** Only this category, or null for all habits. */
    val category: String? = null,
) {
    /** [rows] come in the user's own order. */
    /** Those to avoid come last in any order, because they are no task to do. */
    fun sort(rows: List<HabitRow>): List<HabitRow> = when (order) {
        HabitOrder.OWN -> rows
        HabitOrder.NAME -> rows.sortedWith(compareBy(Collator.getInstance()) { it.name })
        HabitOrder.UNFINISHED_FIRST -> rows.sortedBy { it.finished }
    }.sortedBy { it.type == HabitType.AVOID }

    /** Skipped habits are finished too: there is nothing left to do for them. */
    fun shows(row: HabitRow) = !hideFinished || !row.finished
}

/** Remembers the options on this phone. There must be only one, so that everything sees a change. */
class HomeOptionsStore(context: Context) {
    private val preferences = context.getSharedPreferences("home", Context.MODE_PRIVATE)

    private val current = MutableStateFlow(load())
    val state: StateFlow<HomeOptions> = current.asStateFlow()

    private fun load(): HomeOptions {
        val default = HomeOptions()
        return HomeOptions(
            order = HabitOrder.entries.find { it.name == preferences.getString("order", null) } ?: default.order,
            hideFinished = preferences.getBoolean("hideFinished", default.hideFinished),
            onlyDue = preferences.getBoolean("onlyDue", default.onlyDue),
            compact = preferences.getBoolean("compact", default.compact),
            showSquares = preferences.getBoolean("showSquares", default.showSquares),
            category = preferences.getString("category", default.category),
        )
    }

    fun save(options: HomeOptions) {
        current.value = options
        preferences.edit { write(options) }
    }

    private fun SharedPreferences.Editor.write(options: HomeOptions) {
        putString("order", options.order.name)
        putBoolean("hideFinished", options.hideFinished)
        putBoolean("onlyDue", options.onlyDue)
        putBoolean("compact", options.compact)
        putBoolean("showSquares", options.showSquares)
        putString("category", options.category)
    }
}
