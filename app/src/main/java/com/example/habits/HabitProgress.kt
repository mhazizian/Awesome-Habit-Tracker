package com.example.habits

import java.text.Collator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.TreeSet

/**
 * [OPEN] is a scheduled day on which the target was not reached: missed, or still to do if it is today.
 * [SKIPPED] days count as neither. Habits to avoid only have [CLEAN] days, days on which it [OCCURRED],
 * and [NOT_SCHEDULED] ones before their start or while archived. With a limit, it only [OCCURRED] when that was more
 * than the limit, and was [ALLOWED] otherwise. [FREE] is a day on which a habit with a number
 * of times a week or month was not done, or one with an interval is late, which is neither missed nor left to do.
 */
enum class DayMark { DONE, OPEN, SKIPPED, NOT_SCHEDULED, CLEAN, ALLOWED, OCCURRED, FREE }

/** How often something to avoid happened in a day, week or month that has a limit. */
data class Limit(val used: Int, val max: Int, val period: LimitPeriod) {
    val over get() = used > max
}

val LimitPeriod.streakUnit get() = when (this) {
    LimitPeriod.DAY -> StreakUnit.DAYS
    LimitPeriod.WEEK -> StreakUnit.WEEKS
    LimitPeriod.MONTH -> StreakUnit.MONTHS
}

data class Streaks(val current: Int, val longest: Int)

/** Everything known about one habit. */
data class HabitHistory(
    val habit: Habit,
    val done: Set<LocalDate>,
    val pastSchedules: List<PastSchedule>,
    val skipped: Set<LocalDate> = emptySet(),
    /** Every recorded day, with the target it had. Without one, a day in [done] counts as fully done. */
    val amounts: Map<LocalDate, DayEntry.Amount> = emptyMap(),
    /** The colour of its category. */
    val color: HabitColor = HabitColor.SAFFRON,
    /** Where the weeks of a habit with a number of times a week begin. */
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    /** What the months are of a habit with a number of times a month. */
    val calendar: HabitCalendar = HabitCalendar.GREGORIAN,
    val reminders: List<Reminder> = emptyList(),
    val notes: Map<LocalDate, String> = emptyMap(),
    /** The same for every habit. */
    val pauses: List<Pause> = emptyList(),
) {
    private val past = pastSchedules.sortedBy { it.until }

    private val doneInOrder by lazy { TreeSet(done) }

    val avoid get() = habit.type == HabitType.AVOID

    /** Whether it now has a number of times a week or month. */
    val flexible get() = habit.schedule.flexible
    val streakUnit get() = if (hasLimit) habit.limitPeriod.streakUnit else habit.pattern.rhythm.streakUnit
    val hasLimit get() = avoid && habit.maxTimes > 0

    /** As it stood at the end of [date]. The limit of now is also used for the past. */
    fun limit(date: LocalDate): Limit? {
        if (!hasLimit) return null
        val start = when (habit.limitPeriod) {
            LimitPeriod.DAY -> date
            LimitPeriod.WEEK -> periodStart(date, Rhythm.PER_WEEK)
            LimitPeriod.MONTH -> periodStart(date, Rhythm.PER_MONTH)
        }
        return Limit(dates(start, date).sumOf(::amount).toInt(), habit.maxTimes, habit.limitPeriod)
    }

    fun amount(date: LocalDate): Double = amounts[date]?.amount ?: 0.0

    /** The part of the target that was reached, up to 1. */
    fun fraction(date: LocalDate): Double = when {
        date in done -> 1.0
        else -> amounts[date]?.let { (it.amount / it.target).coerceIn(0.0, 1.0) } ?: 0.0
    }

    fun entry(date: LocalDate): DayEntry? = when {
        date in amounts -> amounts[date]
        date in done -> DayEntry.Amount(habit.target, habit.target)
        date in skipped -> DayEntry.Skipped
        else -> null
    }

    private fun scheduleOn(date: LocalDate): Schedule = past.firstOrNull { it.until >= date }?.schedule ?: habit.activeSchedule

    /** Nothing is expected then. Something to avoid needs no time, so it goes on. */
    private fun isPaused(date: LocalDate): Boolean = !avoid && pauses.any { date in it }

    private fun isIncluded(date: LocalDate): Boolean = scheduleOn(date).includes(date, habit.createdOn, doneInOrder.lower(date))

    private fun isScheduled(date: LocalDate): Boolean = isIncluded(date) && !isPaused(date)

    /** Whether it has an interval on [date], due or not. */
    private fun hasInterval(date: LocalDate): Boolean = !isPaused(date) &&
        scheduleOn(date).pattern.let { it.rhythm == Rhythm.INTERVAL && (it.endsOn == null || date <= it.endsOn) }

    /** Whether the last due day of an interval was missed, so that it can still be done on [date], from which it is then counted. */
    fun isLate(date: LocalDate): Boolean {
        if (avoid || date < habit.createdOn || !hasInterval(date)) return false
        val days = scheduleOn(date).daysInto(date, habit.createdOn, doneInOrder.lower(date))
        return days > 0 && mark(date.minusDays(days)) == DayMark.OPEN
    }

    /** Whether only a pause keeps the habit from being due. */
    fun isDueButPaused(date: LocalDate): Boolean =
        date >= habit.createdOn && isPaused(date) && isIncluded(date)

    private fun periodStart(date: LocalDate, rhythm: Rhythm): LocalDate =
        if (rhythm == Rhythm.PER_MONTH) calendar.monthStart(date) else date.with(TemporalAdjusters.previousOrSame(weekStart))

    private fun periodEnd(start: LocalDate, rhythm: Rhythm): LocalDate =
        (if (rhythm == Rhythm.PER_MONTH) calendar.nextMonth(start) else start.plusWeeks(1)).minusDays(1)

    private fun doneIn(from: LocalDate, to: LocalDate): Int = dates(from, to).count { it in done }

    /** Whether the same number was wanted for all of it. Otherwise there was less time, and it cannot be missed. */
    private fun isWhole(start: LocalDate, end: LocalDate): Boolean {
        val endsOn = scheduleOn(end).pattern.endsOn
        return habit.createdOn <= start && (endsOn == null || endsOn >= end) &&
            past.none { it.until >= start && it.until < end && !it.schedule.sameDays(scheduleOn(it.until.plusDays(1))) } &&
            pauses.none { it.start <= end && (it.end == null || it.end >= start) }
    }

    /** How far the habit's own goal was reached at the end of [date]. Null when it has none. */
    fun goalProgress(date: LocalDate): GoalProgress? {
        if (avoid || habit.goal <= 0) return null
        val (start, next) = when (habit.goalPeriod) {
            GoalPeriod.WEEK -> periodStart(date, Rhythm.PER_WEEK).let { it to it.plusWeeks(1) }
            GoalPeriod.MONTH -> calendar.monthStart(date) to calendar.nextMonth(date)
            GoalPeriod.YEAR -> calendar.yearStart(date) to calendar.nextYear(date)
        }
        val reached = if (habit.countsAmount) amounts.filterKeys { it in start..date }.values.sumOf { it.amount }
        else done.count { it in start..date }.toDouble()
        return GoalProgress(reached, habit.goal, habit.goalPeriod, ChronoUnit.DAYS.between(date, next).toInt() - 1)
    }

    /** As it stood at the end of [date]. Null unless a number of times a week or month was wanted then. */
    fun goal(date: LocalDate): Goal? {
        val schedule = scheduleOn(date)
        if (avoid || !schedule.flexible || !isDue(date)) return null
        val rhythm = schedule.pattern.rhythm
        return Goal(doneIn(periodStart(date, rhythm), date), schedule.pattern.times, rhythm.streakUnit)
    }

    /** How many times were missing in the week or month that ended on [date]. Zero on all other days. */
    fun missingOn(date: LocalDate): Int {
        val schedule = scheduleOn(date)
        if (avoid || !schedule.flexible) return 0
        val rhythm = schedule.pattern.rhythm
        val start = periodStart(date, rhythm)
        if (periodEnd(start, rhythm) != date || !isWhole(start, date)) return 0
        return (schedule.pattern.times - doneIn(start, date)).coerceAtLeast(0)
    }

    /** Whether the habit is expected on [date]: scheduled, and not before the start date. */
    fun isDue(date: LocalDate): Boolean = date >= habit.createdOn && isScheduled(date)

    /** Days before the start date count as not scheduled, unless they were marked done. */
    fun mark(date: LocalDate): DayMark = when {
        avoid -> if (amount(date) > 0) (if (limit(date)?.over == false) DayMark.ALLOWED else DayMark.OCCURRED) else if (isDue(date)) DayMark.CLEAN else DayMark.NOT_SCHEDULED
        date in done -> DayMark.DONE
        isLate(date) -> DayMark.FREE
        !isDue(date) -> DayMark.NOT_SCHEDULED
        scheduleOn(date).flexible -> DayMark.FREE
        date in skipped -> DayMark.SKIPPED
        else -> DayMark.OPEN
    }

    /**
     * Scheduled days done in a row, as they stood on [until]. Skipped days neither break nor add to a streak,
     * and today does not break the current one while it is still open. With an interval, every day done counts. For habits to avoid: finished days without one,
     * or days, weeks or months that stayed within the limit.
     * With a number of times a week or month: weeks or months that reached it, see [streakUnit].
     */
    fun streaks(today: LocalDate, until: LocalDate = today): Streaks {
        val runs = runs(today, until)
        return Streaks(runs.find { it.ongoing }?.length ?: 0, runs.maxOfOrNull { it.length } ?: 0)
    }

    /** All streaks up to [until], oldest first. */
    fun runs(today: LocalDate, until: LocalDate = today): List<Run> {
        if (hasLimit && habit.limitPeriod != LimitPeriod.DAY) return limitRuns(today, until)
        if (avoid) return cleanRuns(today, until)
        if (flexible) return periodRuns(today, until)
        val first = done.minOrNull()?.takeIf { it <= until } ?: return emptyList()
        return runs(
            dates(first, until).map { date ->
                date to when {
                    date in done && hasInterval(date) -> true
                    !isScheduled(date) || scheduleOn(date).flexible -> null
                    date in done -> true
                    date == today || date in skipped -> null
                    else -> false
                }
            },
        )
    }

    /** A week or month counts as soon as it reached the number, and breaks the streak only once it is over. */
    private fun periodRuns(today: LocalDate, until: LocalDate): List<Run> {
        val rhythm = habit.pattern.rhythm
        val first = done.minOrNull()?.takeIf { it <= until } ?: return emptyList()
        val periods = generateSequence(periodStart(first, rhythm)) { periodEnd(it, rhythm).plusDays(1) }.takeWhile { it <= until }
        return runs(
            periods.asIterable().map { start ->
                val end = periodEnd(start, rhythm)
                val asOf = minOf(end, until)
                val pattern = scheduleOn(asOf).pattern
                start to when {
                    pattern.rhythm != rhythm -> null
                    doneIn(start, asOf) >= pattern.times -> true
                    end < today && end <= until && isWhole(start, end) -> false
                    else -> null
                }
            },
        ).map { it.copy(end = minOf(until, periodEnd(it.end, rhythm))) }
    }

    private fun cleanRuns(today: LocalDate, until: LocalDate): List<Run> {
        val first = minOf(habit.createdOn, amounts.keys.minOrNull() ?: habit.createdOn)
        return runs(
            dates(first, until).map { date ->
                date to when (mark(date)) {
                    DayMark.OCCURRED -> false
                    DayMark.CLEAN, DayMark.ALLOWED -> if (date == today) null else true
                    else -> null
                }
            },
        )
    }

    /** A week or month breaks the streak as soon as it is over the limit, and adds to it once it is over and was whole. */
    private fun limitRuns(today: LocalDate, until: LocalDate): List<Run> {
        val rhythm = if (habit.limitPeriod == LimitPeriod.MONTH) Rhythm.PER_MONTH else Rhythm.PER_WEEK
        val first = minOf(habit.createdOn, amounts.keys.minOrNull() ?: habit.createdOn)
        val periods = generateSequence(periodStart(first, rhythm)) { periodEnd(it, rhythm).plusDays(1) }.takeWhile { it <= until }
        return runs(
            periods.asIterable().map { start ->
                val end = periodEnd(start, rhythm)
                start to when {
                    limit(minOf(end, until))?.over == true -> false
                    end < today && end <= until && dates(start, end).all(::isDue) -> true
                    else -> null
                }
            },
        ).map { it.copy(end = periodEnd(it.end, rhythm)) }
    }
}

/** Whether a goal adds up its amounts. Otherwise it counts the days on which the habit was done. */
val Habit.countsAmount get() = type == HabitType.COUNT || type == HabitType.AMOUNT

/** @param daysLeft in the period, after the day it was asked for */
data class GoalProgress(val reached: Double, val target: Double, val period: GoalPeriod, val daysLeft: Int) {
    val left get() = (target - reached).coerceAtLeast(0.0)
    val isReached get() = reached >= target
    val fraction get() = (reached / target).coerceIn(0.0, 1.0)
}

data class HabitRow(
    val id: Long,
    val name: String,
    /** Seven days, oldest first, ending with the day on screen. */
    val week: List<DayMark>,
    /** As it stood at the end of the day on screen. */
    val streak: Int,
    val type: HabitType = HabitType.ONCE,
    /** The amount to reach on the day on screen. */
    val target: Double = 1.0,
    val unit: String = "",
    val color: HabitColor = HabitColor.SAFFRON,
    /** What is recorded for the day on screen. */
    val entry: DayEntry? = null,
    /** For a number of times a week or month, up to the day on screen. */
    val goal: Goal? = null,
    val streakUnit: StreakUnit = StreakUnit.DAYS,
    /** Of a checklist, as it is now. */
    val steps: List<Step> = emptyList(),
    /** For the habit's own goal, up to the day on screen. */
    val progress: GoalProgress? = null,
    /** What the user wrote for the day on screen. */
    val note: String = "",
    /** Of something to avoid, up to the day on screen. */
    val limit: Limit? = null,
    val description: String = "",
    val dayPart: DayPart = DayPart.ANY,
) {
    val mark get() = week.last()

    /** What to record when the habit is marked done as a whole. */
    val full: DayEntry.Amount
        get() = if (type == HabitType.CHECKLIST) DayEntry.Amount(steps.size.toDouble(), steps.size.toDouble(), stepIds)
        else DayEntry.Amount(target, target)
    val stepIds: Set<Long> get() = steps.map { it.id }.toSet()
    val checkedSteps: Set<Long> get() = (entry as? DayEntry.Amount)?.steps.orEmpty()
    val done get() = mark == DayMark.DONE

    /** Without a day on which it is due there is nothing to skip. */
    val canSkip get() = type != HabitType.AVOID && mark != DayMark.FREE && goal == null
    val skipped get() = mark == DayMark.SKIPPED

    /** Nothing is left to do. A habit to avoid never is. */
    val finished get() = done || skipped || goal?.reached == true
    val amount get() = (entry as? DayEntry.Amount)?.amount ?: 0.0
}

/** The habits for [date], which is [today] or an earlier day, split by whether they are scheduled on that day. */
data class DayState(
    val date: LocalDate,
    val today: LocalDate,
    val scheduled: List<HabitRow>,
    val notScheduled: List<HabitRow>,
    val archived: List<HabitRow>,
    /** For the week chart. */
    val shares: DayShares,
    /** The one that [date] is in. */
    val pause: Pause? = null,
    /** The star of [date] in the mosaic. */
    val star: List<StarPiece> = emptyList(),
    /** Days with a whole star in the month of [date]. */
    val wholeDays: Int = 0,
) {
    val doneCount get() = scheduled.count { it.done }

    /** Skipped habits are neither done nor left to do, and neither are those to avoid. */
    val dueCount get() = scheduled.count { it.done || it.mark == DayMark.OPEN }
    val skippedCount get() = scheduled.count { it.skipped }
    val isEmpty get() = scheduled.isEmpty() && notScheduled.isEmpty() && archived.isEmpty()
}

/** [date] is today. The histories are in the user's own order. */
data class HabitsState(val date: LocalDate, val histories: List<HabitHistory>, val pauses: List<Pause> = emptyList()) {
    /** In alphabetical order. */
    val categories: List<String> by lazy { categories(histories) }

    /** The colour of each category, in the same order. */
    val categoryColors: Map<String, HabitColor> by lazy {
        val colors = histories.associate { it.habit.category to it.color }
        categories.associateWith { colors.getValue(it) }
    }

    /** Only the habits of [category], or all of them when it is null or no longer exists. */
    fun of(category: String?): HabitsState =
        if (category == null || category !in categories) this
        else copy(histories = histories.filter { it.habit.category == category })

    private val shares by lazy { DayShares(histories, date) }

    val today by lazy { on(date) }

    /** Works out what the Today screen needs, so that drawing does not have to wait for it. */
    fun prepare() {
        today.shares.week(date)
        categoryColors
    }

    fun on(day: LocalDate): DayState {
        fun row(history: HabitHistory) = HabitRow(
            id = history.habit.id,
            name = history.habit.name,
            week = (6L downTo 0L).map { history.mark(day.minusDays(it)) },
            streak = history.streaks(date, until = day).current,
            type = history.habit.type,
            target = history.amounts[day]?.target ?: history.habit.target,
            unit = history.habit.unit,
            color = history.color,
            entry = history.entry(day),
            goal = history.goal(day),
            streakUnit = history.streakUnit,
            steps = history.habit.steps,
            progress = history.goalProgress(day),
            note = history.notes[day].orEmpty(),
            limit = history.limit(day),
            description = history.habit.description,
            dayPart = history.habit.dayPart,
        )
        val (archived, active) = histories.partition { it.habit.archived }
        val (scheduled, notScheduled) = active.partition { it.isDue(day) || it.isLate(day) }
        return DayState(
            date = day,
            today = date,
            scheduled = scheduled.map(::row),
            notScheduled = notScheduled.map(::row),
            archived = archived.map(::row),
            shares = shares,
            pause = pauses.find { day in it },
            star = starPieces(histories, day),
            wholeDays = wholeDays(histories, day, date, histories.firstOrNull()?.calendar ?: HabitCalendar.GREGORIAN),
        )
    }
}

fun habitsState(
    habits: List<Habit>,
    completions: List<Completion>,
    pastSchedules: List<PastSchedule>,
    skips: List<Skip>,
    today: LocalDate,
    categoryColors: List<CategoryColor> = emptyList(),
    weekStart: DayOfWeek = DayOfWeek.MONDAY,
    calendar: HabitCalendar = HabitCalendar.GREGORIAN,
    reminders: List<Reminder> = emptyList(),
    notes: List<Note> = emptyList(),
    pauses: List<Pause> = emptyList(),
): HabitsState {
    val written = notes.groupBy { it.habitId }
    val amounts = completions.groupBy { it.habitId }
    val skippedDates = skips.groupBy({ it.habitId }, { it.date })
    val schedules = pastSchedules.groupBy { it.habitId }
    val colors = categoryColors.associate { it.category to it.color }
    return HabitsState(
        today,
        habits.map {
            val recorded = amounts[it.id].orEmpty()
            val done = if (it.type == HabitType.AVOID) emptyList() else recorded.filter { day -> day.amount >= day.target }
            HabitHistory(
                it,
                done.map { day -> day.date }.toSet(),
                schedules[it.id].orEmpty(),
                skippedDates[it.id].orEmpty().toSet(),
                recorded.associate { day -> day.date to DayEntry.Amount(day.amount, day.target, day.steps) },
                colors[it.category] ?: HabitColor.SAFFRON,
                weekStart,
                calendar,
                reminders.filter { reminder -> reminder.habitId == it.id },
                written[it.id].orEmpty().associate { note -> note.date to note.text },
                pauses,
            )
        },
        pauses,
    )
}

fun categories(histories: List<HabitHistory>): List<String> =
    histories.map { it.habit.category }.filter { it.isNotEmpty() }.distinct().sortedWith(Collator.getInstance())
