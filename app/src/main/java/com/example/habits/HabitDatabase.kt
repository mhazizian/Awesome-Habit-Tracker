package com.example.habits

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Dao
import androidx.room3.Database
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
import androidx.sqlite.driver.AndroidSQLiteDriver
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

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
)

/** An archived habit keeps its weekdays for when it is restored, but is not scheduled on any day. */
val Habit.activeWeekdays: Set<DayOfWeek> get() = if (archived) emptySet() else weekdays

/** A row means the habit was done on that local calendar date. */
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
data class Completion(val habitId: Long, val date: LocalDate)

/** What the user recorded for a habit on one day. */
enum class DayEntry { DONE, SKIPPED }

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
data class PastSchedule(val habitId: Long, val until: LocalDate, val weekdays: Set<DayOfWeek>)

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

    @Transaction
    suspend fun changeSchedule(habit: Habit, replaced: PastSchedule) {
        addPastSchedule(replaced)
        update(habit)
    }

    /** Also deletes the habit's completions, skips and past schedules. */
    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun delete(habitId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markDone(completion: Completion)

    @Query("DELETE FROM completions WHERE habitId = :habitId AND date = :date")
    suspend fun markNotDone(habitId: Long, date: LocalDate)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markSkipped(skip: Skip)

    @Query("DELETE FROM skips WHERE habitId = :habitId AND date = :date")
    suspend fun markNotSkipped(habitId: Long, date: LocalDate)

    /** Replaces whatever was recorded for the day. Null leaves it open. */
    @Transaction
    suspend fun setEntry(habitId: Long, date: LocalDate, entry: DayEntry?) {
        if (entry != DayEntry.DONE) markNotDone(habitId, date)
        if (entry != DayEntry.SKIPPED) markNotSkipped(habitId, date)
        when (entry) {
            DayEntry.DONE -> markDone(Completion(habitId, date))
            DayEntry.SKIPPED -> markSkipped(Skip(habitId, date))
            null -> Unit
        }
    }
}

/** The stored forms are permanent: changing them needs a migration. */
class Converters {
    /** ISO text, such as 2026-12-23. */
    @ColumnTypeConverter
    fun dateToText(date: LocalDate): String = date.toString()

    @ColumnTypeConverter
    fun textToDate(text: String): LocalDate = LocalDate.parse(text)

    /** One bit per day, Monday lowest. */
    @ColumnTypeConverter
    fun weekdaysToBits(days: Set<DayOfWeek>): Int = days.fold(0) { bits, day -> bits or (1 shl day.ordinal) }

    @ColumnTypeConverter
    fun bitsToWeekdays(bits: Int): Set<DayOfWeek> =
        DayOfWeek.entries.filterTo(mutableSetOf()) { bits and (1 shl it.ordinal) != 0 }
}

@Database(
    entities = [Habit::class, Completion::class, PastSchedule::class, Skip::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@ColumnTypeConverters(Converters::class)
abstract class HabitDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao

    companion object {
        fun open(context: Context, name: String = "habits.db"): HabitDatabase =
            Room.databaseBuilder<HabitDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .build()
    }
}
