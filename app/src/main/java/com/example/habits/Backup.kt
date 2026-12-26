package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Everything that is stored. The settings are null when a file has none. */
data class Backup(
    val habits: List<Habit>,
    val completions: List<Completion>,
    val skips: List<Skip>,
    val pastSchedules: List<PastSchedule>,
    val categoryColors: List<CategoryColor>,
    val reminders: List<Reminder> = emptyList(),
    val notes: List<Note> = emptyList(),
    val pauses: List<Pause> = emptyList(),
    val settings: AppSettings? = null,
    val homeOptions: HomeOptions? = null,
)

/** @param newer the file was written by a newer version of the app, so that nothing can be said about its content */
class BackupException(val newer: Boolean, cause: Throwable? = null) : Exception(cause)

/** Raise it whenever a file of the new form would be misread by an older app, and keep reading all older ones. */
const val BACKUP_FORMAT = 7

private const val PHONE_WEEK_START = "PHONE"

fun Backup.toJson(exportedOn: LocalDate): String = JSONObject()
    .put("app", "habits")
    .put("format", BACKUP_FORMAT)
    .put("exportedOn", exportedOn.toString())
    .put("habits", array(habits) {
        JSONObject()
            .put("id", it.id)
            .put("name", it.name)
            .put("weekdays", weekdayNames(it.weekdays))
            .put("start", it.createdOn.toString())
            .put("archived", it.archived)
            .put("position", it.position)
            .put("type", it.type.name)
            .put("target", it.target)
            .put("unit", it.unit)
            .put("category", it.category)
            .put("schedule", pattern(it.pattern))
            .put("steps", stepsJson(it.steps))
            .put("goal", it.goal)
            .put("goalPeriod", it.goalPeriod.name)
            .put("maxTimes", it.maxTimes)
            .put("limitPeriod", it.limitPeriod.name)
            .put("description", it.description)
            .put("dayPart", it.dayPart.name)
    })
    .put("completions", array(completions) {
        JSONObject().put("habit", it.habitId).put("date", it.date.toString()).put("amount", it.amount).put("target", it.target)
            // Left out when null, which it is for everything but checklists.
            .put("steps", if (it.steps.isEmpty()) null else JSONArray(it.steps.sorted()))
    })
    .put("skips", array(skips) { JSONObject().put("habit", it.habitId).put("date", it.date.toString()) })
    .put("pastSchedules", array(pastSchedules) {
        JSONObject().put("habit", it.habitId).put("until", it.until.toString()).put("weekdays", weekdayNames(it.weekdays))
            .put("schedule", pattern(it.pattern))
    })
    .put("categories", array(categoryColors) { JSONObject().put("name", it.category).put("color", it.color.name) })
    .put("reminders", array(reminders) {
        JSONObject().put("habit", it.habitId).put("time", it.time.toString()).put("weekdays", weekdayNames(it.weekdays))
    })
    .put("notes", array(notes) { JSONObject().put("habit", it.habitId).put("date", it.date.toString()).put("text", it.text) })
    // The end is left out when null.
    .put("pauses", array(pauses) { JSONObject().put("start", it.start.toString()).put("end", it.end?.toString()) })
    .apply {
        settings?.let {
            put(
                "settings",
                JSONObject().put("weekStart", it.weekStart?.name ?: PHONE_WEEK_START).put("calendar", it.calendar.name)
                    // Left out when null.
                    .put("summaryAt", it.summaryAt?.toString()),
            )
        }
        homeOptions?.let {
            put(
                "home",
                JSONObject().put("order", it.order.name).put("finishedLast", it.finishedLast).put("byTime", it.byTime).put("hideFinished", it.hideFinished).put("onlyDue", it.onlyDue)
                    .put("compact", it.compact).put("showSquares", it.showSquares).put("showMosaic", it.showMosaic),
            )
        }
    }
    .toString()

/** Reads and checks the whole file, so that a damaged one is found before anything is replaced. */
@Throws(BackupException::class)
fun parseBackup(text: String): Backup = try {
    val root = JSONObject(text.removePrefix("\uFEFF"))
    require(root.getString("app") == "habits")
    val format = root.getInt("format")
    require(format >= 1)
    if (format > BACKUP_FORMAT) throw BackupException(newer = true)
    Backup(
        habits = root.list("habits") {
            Habit(
                id = getLong("id"),
                name = getString("name"),
                weekdays = weekdays("weekdays"),
                createdOn = date("start"),
                archived = getBoolean("archived"),
                position = getInt("position"),
                type = HabitType.valueOf(getString("type")),
                target = positive("target"),
                unit = getString("unit"),
                category = getString("category"),
                pattern = pattern(),
                // New in format 4, like all that follows about steps, goals, notes and pauses.
                steps = if (format < 4) emptyList() else stepsFrom(getJSONArray("steps")),
                goal = if (format < 4) 0.0 else getDouble("goal").also { require(it.isFinite() && it >= 0) },
                goalPeriod = if (format < 4) GoalPeriod.MONTH else GoalPeriod.valueOf(getString("goalPeriod")),
                // New in format 5.
                maxTimes = if (format < 5) 0 else getInt("maxTimes").also { require(it in 0..MAX_LIMIT) },
                limitPeriod = if (format < 5) LimitPeriod.WEEK else LimitPeriod.valueOf(getString("limitPeriod")),
                // New in format 6.
                description = if (format < 6) "" else getString("description"),
                dayPart = if (format < 6) DayPart.ANY else DayPart.valueOf(getString("dayPart")),
            )
        },
        completions = root.list("completions") {
            val steps = optJSONArray("steps")
            Completion(
                getLong("habit"), date("date"), positive("amount"), positive("target"),
                if (steps == null) emptySet() else List(steps.length()) { steps.getLong(it) }.toSet(),
            )
        },
        skips = root.list("skips") { Skip(getLong("habit"), date("date")) },
        pastSchedules = root.list("pastSchedules") { PastSchedule(getLong("habit"), date("until"), weekdays("weekdays"), pattern()) },
        categoryColors = root.list("categories") { CategoryColor(getString("name"), HabitColor.valueOf(getString("color"))) },
        // New in format 3.
        reminders = if (format < 3) emptyList() else root.list("reminders") {
            Reminder(getLong("habit"), LocalTime.parse(getString("time")), weekdays("weekdays"))
        },
        notes = if (format < 4) emptyList() else root.list("notes") { Note(getLong("habit"), date("date"), getString("text")) },
        pauses = if (format < 4) emptyList() else root.list("pauses") { Pause(date("start"), if (has("end")) date("end") else null) },
        settings = root.optJSONObject("settings")?.run {
            val weekStart = getString("weekStart")
            AppSettings(
                weekStart = if (weekStart == PHONE_WEEK_START) null else DayOfWeek.valueOf(weekStart),
                calendar = HabitCalendar.valueOf(getString("calendar")),
                summaryAt = if (has("summaryAt")) LocalTime.parse(getString("summaryAt")) else null,
            )
        },
        homeOptions = root.optJSONObject("home")?.run {
            HomeOptions(
                order = requireNotNull(HabitOrder.of(getString("order"))),
                finishedLast = if (format < 6) true else getBoolean("finishedLast"),
                byTime = if (format < 6) true else getBoolean("byTime"),
                hideFinished = getBoolean("hideFinished"),
                onlyDue = getBoolean("onlyDue"),
                compact = getBoolean("compact"),
                showSquares = getBoolean("showSquares"),
                // New in format 7.
                showMosaic = if (format < 7) true else getBoolean("showMosaic"),
            )
        },
    ).also(::check)
} catch (e: JSONException) {
    throw BackupException(newer = false, e)
} catch (e: IllegalArgumentException) {
    throw BackupException(newer = false, e)
} catch (e: java.time.DateTimeException) {
    throw BackupException(newer = false, e)
}

/** What the database would refuse, or show wrongly. */
private fun check(backup: Backup) {
    val ids = backup.habits.map { it.id }.toSet()
    require(ids.size == backup.habits.size && ids.all { it > 0 })
    fun <T> unique(keys: List<T>) = require(keys.toSet().size == keys.size)
    unique(backup.completions.map { it.habitId to it.date })
    unique(backup.skips.map { it.habitId to it.date })
    unique(backup.pastSchedules.map { it.habitId to it.until })
    unique(backup.categoryColors.map { it.category })
    unique(backup.reminders.map { it.habitId to it.time })
    require(backup.reminders.all { it.habitId in ids && it.weekdays.isNotEmpty() })
    unique(backup.notes.map { it.habitId to it.date })
    require(backup.notes.all { it.habitId in ids })
    unique(backup.pauses.map { it.start })
    require(backup.pauses.all { it.end == null || it.end >= it.start })
    for (habit in backup.habits) {
        unique(habit.steps.map { it.id })
        require((habit.type == HabitType.CHECKLIST) == habit.steps.isNotEmpty())
        require(habit.type == HabitType.AVOID || habit.maxTimes == 0)
    }
    // A day is never both done and skipped.
    unique(backup.completions.map { it.habitId to it.date } + backup.skips.map { it.habitId to it.date })
    require((backup.completions.map { it.habitId } + backup.skips.map { it.habitId } + backup.pastSchedules.map { it.habitId }).all { it in ids })
}

private fun <T> array(items: List<T>, write: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(write(it)) } }

private fun <T> JSONObject.list(name: String, read: JSONObject.() -> T): List<T> =
    getJSONArray(name).let { array -> List(array.length()) { array.getJSONObject(it).read() } }

private fun weekdayNames(days: Set<DayOfWeek>) = JSONArray().apply { days.sorted().forEach { put(it.name) } }

private fun JSONObject.weekdays(name: String): Set<DayOfWeek> =
    getJSONArray(name).let { array -> List(array.length()) { DayOfWeek.valueOf(array.getString(it)) }.toSet() }

private fun pattern(pattern: Pattern) = JSONObject()
    .put("rhythm", pattern.rhythm.name)
    .put("times", pattern.times)
    .put("monthDays", JSONArray(pattern.monthDays.sorted()))
    .put("calendar", pattern.calendar.name)
    // Left out when null.
    .put("anchor", pattern.anchor?.toString())
    .put("endsOn", pattern.endsOn?.toString())

/** Format 1 only knew days of the week, and has no such part. */
private fun JSONObject.pattern(): Pattern = optJSONObject("schedule")?.run {
    val days = getJSONArray("monthDays")
    Pattern(
        rhythm = Rhythm.valueOf(getString("rhythm")),
        times = getInt("times"),
        monthDays = List(days.length()) { days.getInt(it) }.toSet(),
        calendar = HabitCalendar.valueOf(getString("calendar")),
        anchor = if (has("anchor")) date("anchor") else null,
        endsOn = if (has("endsOn")) date("endsOn") else null,
    ).also { require(it.times in 1..1000 && it.monthDays.all { day -> day in 1..31 }) }
} ?: Pattern()

private fun JSONObject.date(name: String): LocalDate = LocalDate.parse(getString(name))

private fun JSONObject.positive(name: String): Double = getDouble(name).also { require(it.isFinite() && it > 0) }

/**
 * One line per habit and day, from the habit's first day to [today], for Stata, R or Python. Dates are ISO and
 * decimals have a point, whatever the phone's language. Without a byte order mark, which R would read as a letter.
 */
fun toCsv(histories: List<HabitHistory>, today: LocalDate): String = buildString {
    append("habit_id,habit,category,type,unit,archived,date,status,amount,target,note\n")
    for (history in histories) {
        val habit = history.habit
        val first = listOfNotNull(habit.createdOn, history.amounts.keys.minOrNull(), history.skipped.minOrNull(), history.notes.keys.minOrNull()).min()
        val start = listOf(habit.id.toString(), quoted(habit.name), quoted(habit.category), habit.type.name.lowercase(), quoted(habit.unit), if (habit.archived) "1" else "0")
            .joinToString(",")
        for (date in dates(first, today)) {
            val entry = history.amounts[date]
            // The target of a day without an entry is not known: it may have been changed since.
            val target = if (history.avoid) "" else entry?.let { plainNumber(it.target) }.orEmpty()
            append(start).append(',').append(date).append(',').append(csvStatus(history, date, today)).append(',')
                .append(plainNumber(entry?.amount ?: 0.0)).append(',').append(target).append(',')
                .append(quoted(history.notes[date].orEmpty())).append('\n')
        }
    }
}

/** Permanent, because the user's own scripts depend on them. */
private fun csvStatus(history: HabitHistory, date: LocalDate, today: LocalDate): String = when (history.mark(date)) {
    DayMark.DONE -> "done"
    DayMark.OPEN -> if (date == today) "open" else "missed"
    DayMark.SKIPPED -> "skipped"
    DayMark.NOT_SCHEDULED -> if (history.isDueButPaused(date)) "paused" else "not_scheduled"
    DayMark.CLEAN -> "without"
    DayMark.OCCURRED, DayMark.ALLOWED -> "occurred"
    DayMark.FREE -> "free"
}

private fun plainNumber(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

private fun quoted(text: String): String =
    if (text.any { it in ",\"\n\r" }) "\"" + text.replace("\"", "\"\"") + "\"" else text
