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
     * With [finishedLast], a group with nothing left to do goes below the others.
     */
    fun groups(rows: List<HabitRow>, finished: (HabitRow) -> Boolean = HabitRow::finished): List<Pair<DayPart?, List<HabitRow>>> {
        val ordered = ordered(rows, finished)
        if (!byTime || rows.all { it.dayPart == DayPart.ANY }) return listOf(null to ordered)
        val groups = DayPart.entries.map { part -> part to ordered.filter { it.dayPart == part } }.filter { it.second.isNotEmpty() }
        // Habits to avoid are never finished, and would hold a group up all day.
        return if (finishedLast) groups.sortedBy { (_, habits) -> habits.all { finished(it) || it.type == HabitType.AVOID } } else groups
    }

    /**
     * The habits of [groups] with a divider above them, or above the heading of their group: where those with
     * something left to do end. Without [finishedLast] they are mixed, so there is no such place.
     */
    fun dividers(groups: List<Pair<DayPart?, List<HabitRow>>>, finished: (HabitRow) -> Boolean = HabitRow::finished): Set<Long> = buildSet {
        if (!finishedLast) return@buildSet
        var open = false
        for ((_, rows) in groups) {
            val first = if (rows.all { finished(it) || it.type == HabitType.AVOID }) rows.first().takeIf { open } else rows.find(finished)
            if (first != null) add(first.id)
            open = !rows.all { finished(it) || it.type == HabitType.AVOID } && first == null
        }
    }

    /** The same without the groups. */
    fun sort(rows: List<HabitRow>, finished: (HabitRow) -> Boolean = HabitRow::finished): List<HabitRow> = groups(rows, finished).flatMap { it.second }

    /** [rows] come in the user's own order. */
    private fun ordered(rows: List<HabitRow>, finished: (HabitRow) -> Boolean): List<HabitRow> {
        val ordered = when (order) {
            HabitOrder.OWN -> rows
            HabitOrder.NAME -> rows.sortedWith(compareBy(Collator.getInstance()) { it.name })
        }
        return if (finishedLast) ordered.sortedBy(finished) else ordered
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
