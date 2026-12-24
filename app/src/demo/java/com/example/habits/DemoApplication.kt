package com.example.habits

import androidx.core.content.edit
import androidx.room3.withWriteTransaction
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A separate app with its own database. It fills itself with sample data whenever it has no habits. */
class DemoApplication : HabitsApplication() {
    override fun onCreate() {
        super.onCreate()
        // The sample data is a year old, so the line about a copy shows at once.
        getSharedPreferences("backup", MODE_PRIVATE).let { if (!it.contains("since")) it.edit { putString("since", LocalDate.now().minusYears(1).toString()) } }
        CoroutineScope(Dispatchers.IO).launch {
            addSampleData(database, LocalDate.now())
            addTypedSampleData(database, LocalDate.now())
            addFlexibleSampleData(database, LocalDate.now())
            addChecklistSampleData(database, LocalDate.now())
            addLimitedSampleData(database, LocalDate.now())
            addSampleDescriptions(database)
            addSampleTimes(database)
        }
    }
}

private val everyDay = DayOfWeek.entries.toSet()

/** The same every time, apart from the dates, which count back from [today]. */
private suspend fun addSampleData(database: HabitDatabase, today: LocalDate) {
    val random = Random(1)
    val dao = database.habitDao()

    /** [chance] gives the probability of doing the habit, from how many days ago it was. */
    suspend fun add(
        name: String,
        startedDaysAgo: Long,
        days: Set<DayOfWeek> = everyDay,
        past: PastSchedule? = null,
        archivedDaysAgo: Long? = null,
        skippedDaysAgo: LongRange = LongRange.EMPTY,
        chance: (daysAgo: Long, day: DayOfWeek) -> Double,
    ) {
        val start = today.minusDays(startedDaysAgo)
        val id = dao.addLast(Habit(name = name, weekdays = days, createdOn = start, archived = archivedDaysAgo != null))
        past?.let { dao.addPastSchedule(it.copy(habitId = id)) }
        val end = archivedDaysAgo ?: 0L
        if (archivedDaysAgo != null) dao.addPastSchedule(PastSchedule(id, today.minusDays(end + 1), days))
        for (daysAgo in startedDaysAgo downTo if (archivedDaysAgo == null) 0L else end + 1) {
            val date = today.minusDays(daysAgo)
            val scheduled = if (past != null && date <= past.until) past.weekdays else days
            if (date.dayOfWeek in scheduled && random.nextDouble() < chance(daysAgo, date.dayOfWeek)) {
                dao.markDone(Completion(id, date))
            }
        }
        for (daysAgo in skippedDaysAgo) dao.setEntry(id, today.minusDays(daysAgo), DayEntry.Skipped)
    }

    database.withWriteTransaction {
        if (dao.habits().first().isNotEmpty()) return@withWriteTransaction
        // Slowly improving.
        add("Read 20 minutes", 380) { ago, _ -> 0.92 - 0.55 * ago / 380 }
        // Slowly getting worse, and always weaker at the weekend.
        add("Morning walk", 380) { ago, day -> (0.4 + 0.5 * ago / 380) * if (day == SATURDAY || day == SUNDAY) 0.6 else 1.0 }
        // The days changed 60 days ago.
        add(
            "Gym",
            300,
            days = setOf(MONDAY, WEDNESDAY, FRIDAY),
            past = PastSchedule(0, today.minusDays(60), setOf(MONDAY, THURSDAY)),
        ) { _, _ -> 0.75 }
        // Unbroken for the last 45 days apart from three skipped ones, still open today.
        add("Meditate", 150, skippedDaysAgo = 3L..5L) { ago, _ -> if (ago == 0L) 0.0 else if (ago <= 45) 1.0 else 0.5 }
        // Two weeks without anything.
        add("Write 300 words before checking any messages", 200, days = everyDay - SATURDAY - SUNDAY) { ago, _ ->
            if (ago in 30..43) 0.0 else 0.7
        }
        add("Call family", 380, days = setOf(FRIDAY)) { _, _ -> 0.85 }
        add("نوشیدن آب", 90) { _, _ -> 0.65 }
        add("No phone in bed", 12) { _, _ -> 0.5 }
        add("Started today", 0) { _, _ -> 0.0 }
        add("Learn guitar", 300, archivedDaysAgo = 90) { ago, _ -> if (ago > 180) 0.8 else 0.35 }
    }
}

/** One habit of each newer type, and categories with colours for the others. Also reaches sample data made before these existed. */
private suspend fun addTypedSampleData(database: HabitDatabase, today: LocalDate) = database.withWriteTransaction {
    val dao = database.habitDao()
    val existing = dao.habits().first()
    if (existing.any { it.type != HabitType.ONCE }) return@withWriteTransaction
    val categories = mapOf(
        "Read 20 minutes" to "Mind",
        "Morning walk" to "Health",
        "Gym" to "Health",
        "Meditate" to "Mind",
        "Call family" to "People",
    )
    for (habit in existing) {
        val category = categories[habit.name] ?: continue
        dao.update(habit.copy(category = category))
    }
    dao.setCategoryColor(CategoryColor("Health", HabitColor.GREEN))
    dao.setCategoryColor(CategoryColor("Mind", HabitColor.INDIGO))
    dao.setCategoryColor(CategoryColor("People", HabitColor.PINK))
    val random = Random(2)

    suspend fun add(habit: Habit, amount: (daysAgo: Long) -> Double) {
        val id = dao.addLast(habit)
        for (daysAgo in 0L..(today.toEpochDay() - habit.createdOn.toEpochDay())) {
            dao.setEntry(id, today.minusDays(daysAgo), DayEntry.Amount(amount(daysAgo), habit.target))
        }
    }
    add(
        Habit(
            name = "Drink water", weekdays = everyDay, createdOn = today.minusDays(200), type = HabitType.COUNT,
            target = 8.0, unit = "glasses", category = "Health",
        ),
    ) { ago -> if (ago == 0L) 3.0 else random.nextInt(3, 11).toDouble() }
    add(
        Habit(
            name = "Study", weekdays = everyDay - SUNDAY, createdOn = today.minusDays(120), type = HabitType.AMOUNT,
            target = 1.5, unit = "hours", category = "Mind",
        ),
    ) { ago -> if (ago == 0L || today.minusDays(ago).dayOfWeek == SUNDAY) 0.0 else random.nextInt(0, 11) / 4.0 }
    // Less and less often.
    add(
        Habit(
            name = "Bite my nails", weekdays = everyDay, createdOn = today.minusDays(150), type = HabitType.AVOID,
            category = "Health",
        ),
    ) { ago -> if (random.nextDouble() < 0.05 + 0.5 * ago / 150) random.nextInt(1, 4).toDouble() else 0.0 }
}

/** A checklist, minutes for the timer, goals, notes and a holiday. Also reaches sample data made before these existed. */
private suspend fun addChecklistSampleData(database: HabitDatabase, today: LocalDate) = database.withWriteTransaction {
    val dao = database.habitDao()
    val existing = dao.habits().first()
    if (existing.any { it.type == HabitType.CHECKLIST }) return@withWriteTransaction
    val random = Random(4)
    val steps = listOf(Step(1, "Make the bed"), Step(2, "Drink a glass of water"), Step(3, "Stretch for five minutes"), Step(4, "Plan the day"))
    val morning = dao.addLast(
        Habit(name = "Morning routine", weekdays = everyDay, createdOn = today.minusDays(60), type = HabitType.CHECKLIST, target = 4.0, category = "Health", steps = steps),
    )
    for (daysAgo in 0L..60L) {
        // The later the step, the more often it is left out.
        val checked = steps.map { it.id }.filter { random.nextDouble() < if (daysAgo == 0L) 0.5 else 1.05 - it * 0.1 }.toSet()
        dao.setEntry(morning, today.minusDays(daysAgo), DayEntry.Amount(checked.size.toDouble(), 4.0, checked))
    }
    val piano = dao.addLast(
        Habit(
            name = "Practise piano", weekdays = everyDay, createdOn = today.minusDays(60), type = HabitType.AMOUNT,
            target = 25.0, unit = "minutes", category = "Mind", goal = 600.0,
        ),
    )
    for (daysAgo in 1L..60L) dao.setEntry(piano, today.minusDays(daysAgo), DayEntry.Amount(random.nextInt(0, 9) * 5.0, 25.0))
    dao.setNote(Note(piano, today, "Slow practice of the left hand first"))
    dao.setNote(Note(piano, today.minusDays(3), "Finished the first piece"))
    existing.find { it.name == "Read 20 minutes" }?.let { habit ->
        dao.update(habit.copy(goal = 20.0))
        for ((daysAgo, text) in listOf(1L to "Two chapters", 4L to "On the train", 9L to "New book", 20L to "Too tired")) {
            dao.setNote(Note(habit.id, today.minusDays(daysAgo), text))
        }
    }
    dao.setPause(Pause(today.minusDays(43), today.minusDays(37)))
}

/** Also reaches sample data made before there were times of day. */
private suspend fun addSampleTimes(database: HabitDatabase) = database.withWriteTransaction {
    val dao = database.habitDao()
    val habits = dao.habits().first()
    if (habits.any { it.dayPart != DayPart.ANY }) return@withWriteTransaction
    val parts = mapOf(
        "Morning walk" to DayPart.MORNING, "Meditate" to DayPart.MORNING, "Morning routine" to DayPart.MORNING,
        "Coffee after noon" to DayPart.AFTERNOON, "Practise piano" to DayPart.AFTERNOON,
        "Read 20 minutes" to DayPart.EVENING, "No phone in bed" to DayPart.EVENING, "Evening routine" to DayPart.EVENING,
    )
    for (habit in habits) parts[habit.name]?.let { dao.update(habit.copy(dayPart = it)) }
}

/** Also reaches sample data made before descriptions existed. */
private suspend fun addSampleDescriptions(database: HabitDatabase) = database.withWriteTransaction {
    val dao = database.habitDao()
    val habits = dao.habits().first()
    if (habits.any { it.description.isNotEmpty() }) return@withWriteTransaction
    val descriptions = mapOf(
        "Read 20 minutes" to "In bed, before the light goes out",
        "Meditate" to "Ten slow breaths are enough on a busy day, and it does not matter where or when they are taken",
        "نوشیدن آب" to "یک لیوان بعد از هر نماز",
        "Coffee after noon" to "It keeps me awake",
    )
    for (habit in habits) descriptions[habit.name]?.let { dao.update(habit.copy(description = it)) }
}

/** Something to avoid that may happen now and then. Also reaches sample data made before limits existed. */
private suspend fun addLimitedSampleData(database: HabitDatabase, today: LocalDate) = database.withWriteTransaction {
    val dao = database.habitDao()
    if (dao.habits().first().any { it.maxTimes > 0 }) return@withWriteTransaction
    val random = Random(5)
    val id = dao.addLast(
        Habit(
            name = "Coffee after noon", weekdays = everyDay, createdOn = today.minusDays(180), type = HabitType.AVOID,
            category = "Health", maxTimes = 3, limitPeriod = LimitPeriod.WEEK,
        ),
    )
    for (daysAgo in 1L..180L) {
        if (random.nextDouble() < 0.33) dao.setEntry(id, today.minusDays(daysAgo), DayEntry.Amount(1.0))
    }
}

/** One habit of each other rhythm, and a challenge with an end. Also reaches sample data made before these existed. */
private suspend fun addFlexibleSampleData(database: HabitDatabase, today: LocalDate) = database.withWriteTransaction {
    val dao = database.habitDao()
    if (dao.habits().first().any { it.pattern != Pattern() }) return@withWriteTransaction
    val random = Random(3)

    suspend fun add(name: String, startedDaysAgo: Long, pattern: Pattern, category: String, chance: Double) {
        val habit = Habit(name = name, weekdays = everyDay, createdOn = today.minusDays(startedDaysAgo), category = category, pattern = pattern)
        val history = HabitHistory(habit, emptySet(), emptyList())
        val id = dao.addLast(habit)
        for (date in dates(habit.createdOn, today.minusDays(1))) {
            if (history.isDue(date) && random.nextDouble() < chance) dao.markDone(Completion(id, date))
        }
    }
    add("Swim", 200, Pattern(Rhythm.PER_WEEK, 3), "Health", 0.5)
    add("Cook something new", 300, Pattern(Rhythm.PER_MONTH, 4), "", 0.17)
    add("Water the plants", 120, Pattern(Rhythm.INTERVAL, 3), "", 0.85)
    add("Check the budget", 250, Pattern(Rhythm.MONTH_DAYS, monthDays = setOf(1, 15, 31)), "", 0.8)
    add("30 days without sugar", 12, Pattern(endsOn = today.plusDays(17)), "Health", 0.9)
}
