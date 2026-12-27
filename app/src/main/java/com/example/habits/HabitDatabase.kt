package com.example.habits

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import androidx.room3.Update
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/** The stored names are permanent. */
enum class HabitType {
    /** Done or not done. */
    ONCE,

    /** Done when it happened [Habit.target] times in a day. */
    COUNT,

    /** Done when the day's amount, in [Habit.unit], reaches [Habit.target]. */
    AMOUNT,

    /** Something to avoid. Occurrences are counted, and it is never done or missed. */
    AVOID,

    /** Done when all of [Habit.steps] are checked. The amount is the number of checked ones. */
    CHECKLIST,
}

/** One item of a checklist. The [id] stays when it is renamed, and is not used again for another step of the habit. */
data class Step(val id: Long, val name: String) : java.io.Serializable // so that the form can keep them while the screen turns

/** The stored names are permanent. */
enum class LimitPeriod { DAY, WEEK, MONTH }

/** The time of day for a habit, in the order of the Today screen. The stored names are permanent. */
enum class DayPart { MORNING, AFTERNOON, EVENING, ANY }

/** The stored names are permanent. */
enum class GoalPeriod { WEEK, MONTH, YEAR }

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val weekdays: Set<DayOfWeek>,
    /** The start date. The user can change it, so it is not always the day the habit was added. */
    val createdOn: LocalDate,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    /** The user's own order, lowest first. Equal positions keep the order in which the habits were added. */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "ONCE") val type: HabitType = HabitType.ONCE,
    @ColumnInfo(defaultValue = "1") val target: Double = 1.0,
    /** Such as "pages". May be empty. */
    @ColumnInfo(defaultValue = "") val unit: String = "",
    /** The user's own name for a group of habits, or empty. */
    @ColumnInfo(defaultValue = "") val category: String = "",
    @Embedded val pattern: Pattern = Pattern(),
    /** Only for a checklist, whose [target] is their number. */
    @ColumnInfo(defaultValue = "") val steps: List<Step> = emptyList(),
    /** What to reach in every [goalPeriod]: days, or a total amount for a count or an amount. Zero when there is no goal. */
    @ColumnInfo(defaultValue = "0") val goal: Double = 0.0,
    @ColumnInfo(defaultValue = "MONTH") val goalPeriod: GoalPeriod = GoalPeriod.MONTH,
    /** Only for something to avoid: how often it may happen in every [limitPeriod]. Zero when there is no limit. */
    @ColumnInfo(defaultValue = "0") val maxTimes: Int = 0,
    @ColumnInfo(defaultValue = "WEEK") val limitPeriod: LimitPeriod = LimitPeriod.WEEK,
    /** One line in the user's own words, or empty. */
    @ColumnInfo(defaultValue = "") val description: String = "",
    @ColumnInfo(defaultValue = "ANY") val dayPart: DayPart = DayPart.ANY,
)

/** The colour of a category. It stays when the category has no habits left, in case the name is used again. */
@Entity(tableName = "category_colors")
data class CategoryColor(@PrimaryKey val category: String, val color: HabitColor)

val Habit.schedule get() = Schedule(weekdays, pattern)

/** An archived habit keeps its schedule for when it is restored, but is not scheduled on any day. */
val Habit.activeSchedule: Schedule get() = if (archived) Schedule.NEVER else schedule

/**
 * What was done on that local calendar date. The habit counts as done when [amount] reaches [target],
 * which is stored for each day so that a new target does not change the past.
 * For habits to avoid, [amount] is the number of occurrences and [target] means nothing.
 */
@Entity(
    tableName = "completions",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class Completion(
    val habitId: Long,
    val date: LocalDate,
    @ColumnInfo(defaultValue = "1") val amount: Double = 1.0,
    @ColumnInfo(defaultValue = "1") val target: Double = 1.0,
    /** The checked [Step]s of a checklist. */
    @ColumnInfo(defaultValue = "") val steps: Set<Long> = emptySet(),
)

/** What the user recorded for a habit on one day. */
sealed interface DayEntry {
    data class Amount(val amount: Double, val target: Double = 1.0, val steps: Set<Long> = emptySet()) : DayEntry
    data object Skipped : DayEntry
}

/** A row means the habit was deliberately skipped on that local calendar date. A day is never both done and skipped. */
@Entity(
    tableName = "skips",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class Skip(val habitId: Long, val date: LocalDate)

/** The days a habit was scheduled on up to and including [until], before its schedule was changed. */
@Entity(
    tableName = "past_schedules",
    primaryKeys = ["habitId", "until"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PastSchedule(
    val habitId: Long,
    val until: LocalDate,
    val weekdays: Set<DayOfWeek>,
    @Embedded val pattern: Pattern = Pattern(),
) {
    val schedule get() = Schedule(weekdays, pattern)
}

/** Asks for the habit at [time], on those of the [weekdays] on which it is due and not finished. */
@Entity(
    tableName = "reminders",
    primaryKeys = ["habitId", "time"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class Reminder(
    val habitId: Long,
    val time: LocalTime,
    val weekdays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
) : java.io.Serializable // so that the form can keep them while the screen turns

/** What the user wrote about a habit on one day. Independent of whether it was done. */
@Entity(
    tableName = "notes",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class Note(val habitId: Long, val date: LocalDate, val text: String)

/** Such as a holiday: from [start] to [end], or until the user ends it, nothing is scheduled. Habits to avoid go on. */
@Entity(tableName = "pauses")
data class Pause(@PrimaryKey val start: LocalDate, val end: LocalDate? = null) {
    operator fun contains(date: LocalDate) = date >= start && (end == null || date <= end)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY position, id")
    fun habits(): Flow<List<Habit>>

    @Query("SELECT * FROM completions")
    fun completions(): Flow<List<Completion>>

    @Query("SELECT * FROM past_schedules")
    fun pastSchedules(): Flow<List<PastSchedule>>

    @Query("SELECT * FROM skips")
    fun skips(): Flow<List<Skip>>

    @Query("SELECT * FROM category_colors")
    fun categoryColors(): Flow<List<CategoryColor>>

    @Query("SELECT * FROM reminders ORDER BY habitId, time")
    fun reminders(): Flow<List<Reminder>>

    @Query("SELECT * FROM notes")
    fun notes(): Flow<List<Note>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setNote(note: Note)

    @Query("DELETE FROM notes WHERE habitId = :habitId AND date = :date")
    suspend fun deleteNote(habitId: Long, date: LocalDate)

    @Query("SELECT * FROM pauses ORDER BY start")
    fun pauses(): Flow<List<Pause>>

    /** Replaces the one that starts on the same day. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setPause(pause: Pause)

    @Query("DELETE FROM pauses WHERE start = :start")
    suspend fun deletePause(start: LocalDate)

    @Insert
    suspend fun addReminders(reminders: List<Reminder>)

    @Query("DELETE FROM reminders WHERE habitId = :habitId")
    suspend fun deleteReminders(habitId: Long)

    /** Replaces all reminders of the habit. The number of the habit in [reminders] does not matter. */
    @Transaction
    suspend fun setReminders(habitId: Long, reminders: List<Reminder>) {
        deleteReminders(habitId)
        addReminders(reminders.map { it.copy(habitId = habitId) })
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setCategoryColor(color: CategoryColor)

    @Insert
    suspend fun add(habit: Habit): Long

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM habits")
    suspend fun nextPosition(): Int

    @Transaction
    suspend fun addLast(habit: Habit): Long = add(habit.copy(position = nextPosition()))

    @Query("UPDATE habits SET position = :position WHERE id = :habitId")
    suspend fun setPosition(habitId: Long, position: Int)

    @Transaction
    suspend fun reorder(habitIds: List<Long>) = habitIds.forEachIndexed { index, id -> setPosition(id, index) }

    @Update
    suspend fun update(habit: Habit)

    /** Keeps an existing row: after a second change on one day, the first row has the schedule that was really used. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addPastSchedule(schedule: PastSchedule)

    /** For intervals counted from the start date, so that a new one does not move them. */
    @Query("UPDATE past_schedules SET anchor = :start WHERE habitId = :habitId AND rhythm = 'INTERVAL' AND anchor IS NULL")
    suspend fun fixPastIntervals(habitId: Long, start: LocalDate)

    /** @param replaced null when the days up to now need no schedule of their own */
    @Transaction
    suspend fun changeSchedule(habit: Habit, replaced: PastSchedule?, oldStart: LocalDate) {
        if (replaced != null) addPastSchedule(replaced)
        if (habit.createdOn != oldStart) fixPastIntervals(habit.id, oldStart)
        update(habit)
    }

    /** Also deletes the habit's completions, skips, past schedules, reminders and notes. */
    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun delete(habitId: Long)

    /** Replaces the amount of that day, if there is one. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markDone(completion: Completion)

    @Query("SELECT * FROM completions WHERE habitId = :habitId AND date = :date")
    suspend fun completion(habitId: Long, date: LocalDate): Completion?

    @Query("UPDATE completions SET target = :target WHERE habitId = :habitId AND date = :date")
    suspend fun changeTarget(habitId: Long, date: LocalDate, target: Double)

    /** Reads the stored amount instead of the one on screen, so that quick taps are all counted. */
    @Transaction
    suspend fun addAmount(habitId: Long, date: LocalDate, amount: Double, target: Double) {
        val before = completion(habitId, date)?.amount ?: 0.0
        setEntry(habitId, date, DayEntry.Amount(before + amount, target))
    }

    suspend fun addOne(habitId: Long, date: LocalDate, target: Double) = addAmount(habitId, date, 1.0, target)

    /** Checks or unchecks [step]. [all] are the steps of the habit now, which the day is then measured by. */
    @Transaction
    suspend fun toggleStep(habitId: Long, date: LocalDate, step: Long, all: Set<Long>) {
        val before = completion(habitId, date)?.steps.orEmpty().intersect(all)
        val after = if (step in before) before - step else before + step
        setEntry(habitId, date, DayEntry.Amount(after.size.toDouble(), all.size.toDouble(), after))
    }

    /** Measures what is recorded for [date] by the new steps [all]. */
    @Transaction
    suspend fun changeSteps(habitId: Long, date: LocalDate, all: Set<Long>) {
        val left = completion(habitId, date)?.steps?.intersect(all) ?: return
        setEntry(habitId, date, DayEntry.Amount(left.size.toDouble(), all.size.toDouble(), left))
    }

    @Query("DELETE FROM completions WHERE habitId = :habitId AND date = :date")
    suspend fun markNotDone(habitId: Long, date: LocalDate)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markSkipped(skip: Skip)

    @Query("DELETE FROM skips WHERE habitId = :habitId AND date = :date")
    suspend fun markNotSkipped(habitId: Long, date: LocalDate)

    /** Replaces whatever was recorded for the day. Null leaves it open. */
    @Transaction
    suspend fun setEntry(habitId: Long, date: LocalDate, entry: DayEntry?) {
        markNotDone(habitId, date)
        markNotSkipped(habitId, date)
        when (entry) {
            is DayEntry.Amount -> if (entry.amount > 0) markDone(Completion(habitId, date, entry.amount, entry.target, entry.steps))
            DayEntry.Skipped -> markSkipped(Skip(habitId, date))
            null -> Unit
        }
    }
}

/** Reads and replaces everything at once, for export and import. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM habits ORDER BY position, id")
    suspend fun habits(): List<Habit>

    @Query("SELECT * FROM completions ORDER BY habitId, date")
    suspend fun completions(): List<Completion>

    @Query("SELECT * FROM skips ORDER BY habitId, date")
    suspend fun skips(): List<Skip>

    @Query("SELECT * FROM past_schedules ORDER BY habitId, until")
    suspend fun pastSchedules(): List<PastSchedule>

    @Query("SELECT * FROM category_colors ORDER BY category")
    suspend fun categoryColors(): List<CategoryColor>

    @Query("SELECT * FROM reminders ORDER BY habitId, time")
    suspend fun reminders(): List<Reminder>

    @Query("SELECT * FROM notes ORDER BY habitId, date")
    suspend fun notes(): List<Note>

    @Query("SELECT * FROM pauses ORDER BY start")
    suspend fun pauses(): List<Pause>

    @Transaction
    suspend fun read() =
        Backup(habits(), completions(), skips(), pastSchedules(), categoryColors(), reminders(), notes(), pauses())

    /** Also deletes all completions, skips, past schedules, reminders and notes. */
    @Query("DELETE FROM habits")
    suspend fun deleteHabits()

    @Query("DELETE FROM category_colors")
    suspend fun deleteCategoryColors()

    @Query("DELETE FROM pauses")
    suspend fun deletePauses()

    @Insert
    suspend fun addHabits(habits: List<Habit>)

    @Insert
    suspend fun addCompletions(completions: List<Completion>)

    @Insert
    suspend fun addSkips(skips: List<Skip>)

    @Insert
    suspend fun addPastSchedules(schedules: List<PastSchedule>)

    @Insert
    suspend fun addCategoryColors(colors: List<CategoryColor>)

    @Insert
    suspend fun addReminders(reminders: List<Reminder>)

    @Insert
    suspend fun addNotes(notes: List<Note>)

    @Insert
    suspend fun addPauses(pauses: List<Pause>)

    /** Either everything is replaced or, when anything fails, nothing. */
    @Transaction
    suspend fun replaceAll(backup: Backup) {
        deleteHabits()
        deleteCategoryColors()
        deletePauses()
        addHabits(backup.habits)
        addCompletions(backup.completions)
        addSkips(backup.skips)
        addPastSchedules(backup.pastSchedules)
        addCategoryColors(backup.categoryColors)
        addReminders(backup.reminders)
        addNotes(backup.notes)
        addPauses(backup.pauses)
    }
}

/** The stored forms are permanent: changing them needs a migration. */
class Converters {
    /** ISO text, such as 2026-12-23. */
    @ColumnTypeConverter
    fun dateToText(date: LocalDate): String = date.toString()

    @ColumnTypeConverter
    fun textToDate(text: String): LocalDate = LocalDate.parse(text)

    /** Such as 08:30. */
    @ColumnTypeConverter
    fun timeToText(time: LocalTime): String = time.toString()

    @ColumnTypeConverter
    fun textToTime(text: String): LocalTime = LocalTime.parse(text)

    /** One bit per day, Monday lowest. */
    @ColumnTypeConverter
    fun weekdaysToBits(days: Set<DayOfWeek>): Int = days.fold(0) { bits, day -> bits or (1 shl day.ordinal) }

    @ColumnTypeConverter
    fun bitsToWeekdays(bits: Int): Set<DayOfWeek> =
        DayOfWeek.entries.filterTo(mutableSetOf()) { bits and (1 shl it.ordinal) != 0 }

    /** One bit per day, the 1st lowest. */
    @ColumnTypeConverter
    fun monthDaysToBits(days: Set<Int>): Int = days.fold(0) { bits, day -> bits or (1 shl (day - 1)) }

    @ColumnTypeConverter
    fun bitsToMonthDays(bits: Int): Set<Int> = (1..31).filterTo(mutableSetOf()) { bits and (1 shl (it - 1)) != 0 }

    /** Such as [{"id":1,"name":"Brush teeth"}], in the order of the list. Empty text for none. */
    @ColumnTypeConverter
    fun stepsToText(steps: List<Step>): String = if (steps.isEmpty()) "" else stepsJson(steps).toString()

    @ColumnTypeConverter
    fun textToSteps(text: String): List<Step> = if (text.isEmpty()) emptyList() else stepsFrom(JSONArray(text))

    /** Such as "1,4". */
    @ColumnTypeConverter
    fun stepIdsToText(ids: Set<Long>): String = ids.sorted().joinToString(",")

    @ColumnTypeConverter
    fun textToStepIds(text: String): Set<Long> = if (text.isEmpty()) emptySet() else text.split(",").map { it.toLong() }.toSet()
}

fun stepsJson(steps: List<Step>) = JSONArray().apply { steps.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } }

fun stepsFrom(array: JSONArray): List<Step> =
    List(array.length()) { array.getJSONObject(it).run { Step(getLong("id"), getString("name")) } }

/**
 * Moves the colours from the habits to their categories. A category gets the colour of its first habit,
 * but rather a chosen one than the default. Written by hand because the old column must be read before it goes,
 * and SQLite on Android 10 cannot drop a column.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE `category_colors` (`category` TEXT NOT NULL, `color` TEXT NOT NULL, PRIMARY KEY(`category`))")
        connection.execSQL(
            "INSERT INTO category_colors SELECT DISTINCT category, (SELECT color FROM habits h WHERE h.category = habits.category " +
                "ORDER BY color = 'SAFFRON', archived, position, id LIMIT 1) FROM habits WHERE category <> ''",
        )
        connection.execSQL(
            "CREATE TABLE `habits_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`weekdays` INTEGER NOT NULL, `createdOn` TEXT NOT NULL, `archived` INTEGER NOT NULL DEFAULT 0, " +
                "`position` INTEGER NOT NULL DEFAULT 0, `type` TEXT NOT NULL DEFAULT 'ONCE', `target` REAL NOT NULL DEFAULT 1, " +
                "`unit` TEXT NOT NULL DEFAULT '', `category` TEXT NOT NULL DEFAULT '')",
        )
        val columns = "id, name, weekdays, createdOn, archived, position, type, target, unit, category"
        connection.execSQL("INSERT INTO habits_new ($columns) SELECT $columns FROM habits")
        // Foreign keys are off during a migration, so this does not delete the completions.
        connection.execSQL("DROP TABLE habits")
        connection.execSQL("ALTER TABLE habits_new RENAME TO habits")
    }
}

@Database(
    entities = [
        Habit::class, Completion::class, PastSchedule::class, Skip::class, CategoryColor::class, Reminder::class,
        Note::class, Pause::class,
    ],
    version = 11,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
    ],
)
@ColumnTypeConverters(Converters::class)
abstract class HabitDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun backupDao(): BackupDao

    companion object {
        fun open(context: Context, name: String = "habits.db"): HabitDatabase =
            Room.databaseBuilder<HabitDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(MIGRATION_4_5)
                .build()
    }
}
