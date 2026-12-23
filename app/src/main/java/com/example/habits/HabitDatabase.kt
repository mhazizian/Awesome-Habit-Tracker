package com.example.habits

import android.content.Context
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
import androidx.sqlite.driver.AndroidSQLiteDriver
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val weekdays: Set<DayOfWeek>,
    val createdOn: LocalDate,
)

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

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY id")
    fun habits(): Flow<List<Habit>>

    @Query("SELECT * FROM completions")
    fun completions(): Flow<List<Completion>>

    @Insert
    suspend fun add(habit: Habit): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markDone(completion: Completion)

    @Query("DELETE FROM completions WHERE habitId = :habitId AND date = :date")
    suspend fun markNotDone(habitId: Long, date: LocalDate)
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

@Database(entities = [Habit::class, Completion::class], version = 1)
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
