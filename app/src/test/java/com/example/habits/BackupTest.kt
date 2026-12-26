package com.example.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val day = LocalDate.of(2026, 12, 23)
    private val everyDay = DayOfWeek.entries.toSet()
    private val backup = Backup(
        habits = listOf(
            Habit(7, "نوشیدن \"آب\", 2\n", everyDay, day.minusDays(3), type = HabitType.AMOUNT, target = 1.5, unit = "l", category = "Health"),
            Habit(3, "Walk", setOf(DayOfWeek.MONDAY), day.minusDays(9), archived = true, position = 1, pattern = Pattern(Rhythm.INTERVAL, 3, anchor = day.minusDays(5), endsOn = day.plusDays(9))),
            Habit(4, "Morning", everyDay, day.minusDays(1), position = 2, type = HabitType.CHECKLIST, target = 2.0, steps = listOf(Step(5, "Tea, hot"), Step(2, "نرمش")), goal = 20.0, goalPeriod = GoalPeriod.YEAR),
            Habit(5, "Coffee", everyDay, day.minusDays(1), position = 3, type = HabitType.AVOID, maxTimes = 3, limitPeriod = LimitPeriod.MONTH, description = "Only \"decaf\" after noon", dayPart = DayPart.AFTERNOON),
        ),
        completions = listOf(Completion(7, day.minusDays(2), 0.1, 1.5), Completion(7, day.minusDays(1), 2.0, 1.5), Completion(4, day, 1.0, 2.0, setOf(5))),
        skips = listOf(Skip(7, day)),
        pastSchedules = listOf(PastSchedule(3, day.minusDays(1), emptySet(), Pattern(Rhythm.MONTH_DAYS, monthDays = setOf(1, 31), calendar = HabitCalendar.JALALI))),
        categoryColors = listOf(CategoryColor("Health", HabitColor.TEAL)),
        reminders = listOf(Reminder(7, LocalTime.of(8, 0)), Reminder(7, LocalTime.of(21, 30), setOf(DayOfWeek.FRIDAY))),
        notes = listOf(Note(7, day.minusDays(1), "a \"note\",\nin two lines")),
        pauses = listOf(Pause(day.minusDays(30), day.minusDays(20)), Pause(day.plusDays(3))),
        settings = AppSettings(weekStart = null, calendar = HabitCalendar.JALALI, summaryAt = LocalTime.of(20, 15)),
        homeOptions = HomeOptions(HabitOrder.NAME, finishedLast = false, byTime = false, hideFinished = true, compact = true, showSquares = false, showMosaic = false),
    )

    @Test
    fun `everything comes back from the file`() {
        assertEquals(backup, parseBackup(backup.toJson(day)))
        val monday = backup.copy(settings = AppSettings(DayOfWeek.MONDAY), homeOptions = null)
        assertEquals(monday, parseBackup("\uFEFF" + monday.toJson(day)))
    }

    /** Never change this text: files like it exist outside the app. */
    @Test
    fun `files of format 1 can still be read`() {
        val file = """{"app":"habits","format":1,"exportedOn":"2026-12-23",
            "habits":[{"id":7,"name":"Read","weekdays":["MONDAY","FRIDAY"],"start":"2026-12-01","archived":false,"position":2,
            "type":"COUNT","target":3,"unit":"pages","category":"Mind"}],
            "completions":[{"habit":7,"date":"2026-12-21","amount":2,"target":3}],"skips":[{"habit":7,"date":"2026-12-18"}],
            "pastSchedules":[{"habit":7,"until":"2026-12-10","weekdays":["SUNDAY"]}],"categories":[{"name":"Mind","color":"BLUE"}],
            "settings":{"weekStart":"SATURDAY","calendar":"GREGORIAN"},
            "home":{"order":"OWN","hideFinished":false,"onlyDue":true,"compact":false,"showSquares":true}}"""
        assertEquals(
            Backup(
                listOf(
                    Habit(
                        7, "Read", setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalDate.of(2026, 12, 1), position = 2,
                        type = HabitType.COUNT, target = 3.0, unit = "pages", category = "Mind",
                    ),
                ),
                listOf(Completion(7, LocalDate.of(2026, 12, 21), 2.0, 3.0)),
                listOf(Skip(7, LocalDate.of(2026, 12, 18))),
                listOf(PastSchedule(7, LocalDate.of(2026, 12, 10), setOf(DayOfWeek.SUNDAY))),
                listOf(CategoryColor("Mind", HabitColor.BLUE)),
                settings = AppSettings(),
                homeOptions = HomeOptions(onlyDue = true),
            ),
            parseBackup(file),
        )
    }

    /** Never change this text either. */
    @Test
    fun `files of format 2 can still be read`() {
        val file = """{"app":"habits","format":2,"exportedOn":"2026-12-23",
            "habits":[{"id":7,"name":"Swim","weekdays":["MONDAY"],"start":"2026-12-01","archived":false,"position":0,
            "type":"ONCE","target":1,"unit":"","category":"",
            "schedule":{"rhythm":"MONTH_DAYS","times":1,"monthDays":[1,31],"calendar":"JALALI","endsOn":"2027-01-01"}}],
            "completions":[],"skips":[],"pastSchedules":[{"habit":7,"until":"2026-12-10","weekdays":["SUNDAY"],
            "schedule":{"rhythm":"INTERVAL","times":3,"monthDays":[],"calendar":"GREGORIAN","anchor":"2026-12-02"}}],"categories":[]}"""
        val pattern = Pattern(Rhythm.MONTH_DAYS, monthDays = setOf(1, 31), calendar = HabitCalendar.JALALI, endsOn = LocalDate.of(2027, 1, 1))
        val before = Pattern(Rhythm.INTERVAL, 3, anchor = LocalDate.of(2026, 12, 2))
        assertEquals(
            Backup(
                listOf(Habit(7, "Swim", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 1), pattern = pattern)),
                emptyList(),
                emptyList(),
                listOf(PastSchedule(7, LocalDate.of(2026, 12, 10), setOf(DayOfWeek.SUNDAY), before)),
                emptyList(),
            ),
            parseBackup(file),
        )
    }

    /** Never change this text either. */
    @Test
    fun `files of format 3 can still be read`() {
        val file = """{"app":"habits","format":3,"exportedOn":"2026-12-23",
            "habits":[{"id":7,"name":"Swim","weekdays":["MONDAY"],"start":"2026-12-01","archived":false,"position":0,
            "type":"AMOUNT","target":2,"unit":"km","category":"",
            "schedule":{"rhythm":"WEEKDAYS","times":1,"monthDays":[],"calendar":"GREGORIAN"}}],
            "completions":[{"habit":7,"date":"2026-12-21","amount":1.5,"target":2}],"skips":[],"pastSchedules":[],"categories":[],
            "reminders":[{"habit":7,"time":"08:30","weekdays":["MONDAY"]}],
            "settings":{"weekStart":"SATURDAY","calendar":"JALALI","summaryAt":"21:00"}}"""
        assertEquals(
            Backup(
                listOf(Habit(7, "Swim", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 1), type = HabitType.AMOUNT, target = 2.0, unit = "km")),
                listOf(Completion(7, LocalDate.of(2026, 12, 21), 1.5, 2.0)),
                emptyList(),
                emptyList(),
                emptyList(),
                listOf(Reminder(7, LocalTime.of(8, 30), setOf(DayOfWeek.MONDAY))),
                settings = AppSettings(calendar = HabitCalendar.JALALI, summaryAt = LocalTime.of(21, 0)),
            ),
            parseBackup(file),
        )
    }

    /** Never change this text either. */
    @Test
    fun `files of format 4 can still be read`() {
        val file = """{"app":"habits","format":4,"exportedOn":"2026-12-24",
            "habits":[{"id":7,"name":"Morning","weekdays":["MONDAY"],"start":"2026-12-01","archived":false,"position":0,
            "type":"CHECKLIST","target":1,"unit":"","category":"",
            "schedule":{"rhythm":"WEEKDAYS","times":1,"monthDays":[],"calendar":"GREGORIAN"},
            "steps":[{"id":5,"name":"Tea"}],"goal":20,"goalPeriod":"YEAR"}],
            "completions":[{"habit":7,"date":"2026-12-21","amount":1,"target":1,"steps":[5]}],"skips":[],"pastSchedules":[],"categories":[],
            "reminders":[],"notes":[{"habit":7,"date":"2026-12-21","text":"early"}],"pauses":[{"start":"2026-12-10","end":"2026-12-12"}]}"""
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(
            Backup(
                listOf(
                    Habit(
                        7, "Morning", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 1), type = HabitType.CHECKLIST,
                        steps = listOf(Step(5, "Tea")), goal = 20.0, goalPeriod = GoalPeriod.YEAR,
                    ),
                ),
                listOf(Completion(7, monday, steps = setOf(5))),
                emptyList(),
                emptyList(),
                emptyList(),
                notes = listOf(Note(7, monday, "early")),
                pauses = listOf(Pause(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12))),
            ),
            parseBackup(file),
        )
    }

    /** Never change this text either. */
    @Test
    fun `files of format 5 can still be read`() {
        val file = """{"app":"habits","format":5,"exportedOn":"2026-12-24",
            "habits":[{"id":7,"name":"Coffee","weekdays":["MONDAY"],"start":"2026-12-01","archived":false,"position":0,
            "type":"AVOID","target":1,"unit":"","category":"",
            "schedule":{"rhythm":"WEEKDAYS","times":1,"monthDays":[],"calendar":"GREGORIAN"},
            "steps":[],"goal":0,"goalPeriod":"MONTH","maxTimes":3,"limitPeriod":"DAY"}],
            "completions":[{"habit":7,"date":"2026-12-21","amount":2,"target":1}],"skips":[],"pastSchedules":[],"categories":[],
            "reminders":[],"notes":[],"pauses":[],
            "home":{"order":"UNFINISHED_FIRST","hideFinished":false,"onlyDue":true,"compact":false,"showSquares":true}}"""
        assertEquals(
            Backup(
                listOf(
                    Habit(
                        7, "Coffee", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 1), type = HabitType.AVOID,
                        maxTimes = 3, limitPeriod = LimitPeriod.DAY,
                    ),
                ),
                listOf(Completion(7, LocalDate.of(2026, 12, 21), 2.0)),
                emptyList(),
                emptyList(),
                emptyList(),
                homeOptions = HomeOptions(onlyDue = true),
            ),
            parseBackup(file),
        )
    }

    /** Never change this text either. */
    @Test
    fun `files of format 6 can still be read`() {
        val file = """{"app":"habits","format":6,"exportedOn":"2026-12-26",
            "habits":[{"id":7,"name":"Read","weekdays":["MONDAY"],"start":"2026-12-01","archived":false,"position":0,
            "type":"ONCE","target":1,"unit":"","category":"",
            "schedule":{"rhythm":"WEEKDAYS","times":1,"monthDays":[],"calendar":"GREGORIAN"},
            "steps":[],"goal":0,"goalPeriod":"MONTH","maxTimes":0,"limitPeriod":"WEEK","description":"In bed","dayPart":"EVENING"}],
            "completions":[{"habit":7,"date":"2026-12-21","amount":1,"target":1}],"skips":[],"pastSchedules":[],"categories":[],
            "reminders":[],"notes":[],"pauses":[],
            "home":{"order":"NAME","finishedLast":false,"byTime":false,"hideFinished":false,"onlyDue":true,"compact":false,"showSquares":false}}"""
        assertEquals(
            Backup(
                listOf(Habit(7, "Read", setOf(DayOfWeek.MONDAY), LocalDate.of(2026, 12, 1), description = "In bed", dayPart = DayPart.EVENING)),
                listOf(Completion(7, LocalDate.of(2026, 12, 21))),
                emptyList(),
                emptyList(),
                emptyList(),
                homeOptions = HomeOptions(HabitOrder.NAME, finishedLast = false, byTime = false, onlyDue = true, showSquares = false),
            ),
            parseBackup(file),
        )
    }

    @Test
    fun `damaged files are refused`() {
        val good = backup.toJson(day)
        val bad = listOf(
            "", "hello", "{}", "[]", good.dropLast(20),
            good.replace("\"habits\",", "\"other\","),
            good.replace("2026-12-22", "2026-13-22"),
            good.replace("AMOUNT", "NEW"),
            good.replace("\"times\":3", "\"times\":0"),
            good.replace("[1,31]", "[1,32]"),
            good.replace("21:30", "25:30"),
            backup.copy(notes = listOf(Note(99, day, "x"))).toJson(day),
            backup.copy(pauses = listOf(Pause(day, day.minusDays(1)))).toJson(day),
            good.replace("\"maxTimes\":3", "\"maxTimes\":-1"),
            good.replace("\"AVOID\"", "\"ONCE\""), // a limit for something to do
            good.replace("CHECKLIST", "ONCE"), // steps without a checklist
            backup.copy(reminders = listOf(Reminder(99, LocalTime.NOON))).toJson(day),
            backup.copy(habits = backup.habits.take(1)).toJson(day), // a schedule without its habit
            backup.copy(habits = backup.habits + backup.habits).toJson(day),
            backup.copy(skips = listOf(Skip(7, day.minusDays(1)))).toJson(day), // done and skipped
            backup.copy(completions = listOf(Completion(7, day.minusDays(1), 1.0, 0.0))).toJson(day),
        )
        for (text in bad) assertFalse(assertThrows(text, BackupException::class.java) { parseBackup(text) }.newer)
        val newer = good.replace("\"format\":$BACKUP_FORMAT", "\"format\":${BACKUP_FORMAT + 1}")
        assertTrue(assertThrows(BackupException::class.java) { parseBackup(newer) }.newer)
    }

    @Test
    fun `the table has one line per habit and day`() {
        val histories = with(backup) { habitsState(habits, completions, pastSchedules, skips, day, notes = notes).histories }
        val start = "7,\"نوشیدن \"\"آب\"\", 2\n\",Health,amount,l,0,"
        assertEquals(
            "habit_id,habit,category,type,unit,archived,date,status,amount,target,note\n" +
                start + "2026-12-20,missed,0,,\n" +
                start + "2026-12-21,missed,0.1,1.5,\n" +
                start + "2026-12-22,done,2,1.5,\"a \"\"note\"\",\nin two lines\"\n" +
                start + "2026-12-23,skipped,0,,\n",
            toCsv(histories.take(1), day),
        )
        assertEquals(1 + 10, toCsv(histories.subList(1, 2), day).trim().lines().size)
    }

    @Test
    fun `a missing copy is mentioned after two weeks`() {
        val state = BackupState(since = day.minusDays(14))
        assertTrue(state.needsReminder(day))
        assertFalse(state.needsReminder(day.minusDays(1)))
        assertTrue(state.copy(weekly = true, copyFailed = true).needsReminder(day)) // nothing was saved
        assertFalse(BackupState().needsReminder(day))
        for (settled in listOf(state.copy(weekly = true), state.copy(hasCopy = true), state.copy(reminderClosed = true))) assertFalse(settled.needsReminder(day))
    }

    @Test
    fun `a copy or a check for updates is due after a week or when the clock was wrong`() {
        assertTrue(isWeekOver(null, day))
        assertFalse(isWeekOver(day, day))
        assertFalse(isWeekOver(day.minusDays(6), day))
        assertTrue(isWeekOver(day.minusDays(7), day))
        assertTrue(isWeekOver(day.plusDays(1), day))
    }
}
