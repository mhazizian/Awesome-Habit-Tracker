package com.example.habits

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * There is only one alarm, for the next moment at which any habit has a reminder. When it goes off, everything since
 * that moment is shown, and the next one is planned. So nothing is lost when Android is late or the phone was off.
 */
class ReminderScheduler(private val context: Context) {
    private val preferences = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = NotificationManagerCompat.from(context)
    private val lock = Mutex()

    /** Asked for each time, because the language can change while the app runs. */
    private val texts get() = context.inAppLanguage()

    suspend fun sync(state: HabitsState, summaryAt: LocalTime?) = lock.withLock {
        val now = LocalDateTime.now()
        val planned = preferences.getString(NEXT, null)?.let(LocalDateTime::parse)
        val snoozed = snoozes()
        val again = dueSnoozes(snoozed, state.histories, now)
        val waiting = snoozed.filter { it.at > now }
        // Otherwise a reminder that was just added for an earlier time would go off at once.
        if (planned != null && planned <= now) {
            (dueReminders(state.histories, planned, now) + again).distinct().forEach { (history, date) -> show(state, history, date) }
            summary(state, summaryAt, planned, now)?.let { (date, rows) -> showSummary(date, rows) }
        }
        val next = listOfNotNull(
            nextMoment(state.histories.filter { !it.habit.archived }.flatMap { it.reminders }, summaryAt, now),
            waiting.minOfOrNull { it.at },
        ).minOrNull()
        preferences.edit(commit = true) {
            putString(NEXT, next?.toString())
            putStringSet(SNOOZED, waiting.map { it.toString() }.toSet())
        }
        plan(next)
        removeFinished(state)
    }

    private fun snoozes() = preferences.getStringSet(SNOOZED, null).orEmpty().map(Snooze::parse)

    /** Takes the reminder away and shows it again in an hour. Must be followed by [sync], which plans the alarm. */
    suspend fun snooze(habitId: Long, date: LocalDate) = lock.withLock {
        val others = snoozes().filter { it.habitId != habitId }
        val again = Snooze(habitId, date, LocalDateTime.now().plusHours(1))
        preferences.edit(commit = true) { putStringSet(SNOOZED, (others + again).map { it.toString() }.toSet()) }
        remove(habitId)
    }

    private fun plan(next: LocalDateTime?) {
        val zone = ZoneId.systemDefault()
        // For the widgets. It does not wake the phone, because nobody sees them while it sleeps.
        alarms.set(
            AlarmManager.RTC,
            LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            broadcast(ReminderReceiver.NEW_DAY),
        )
        val alarm = broadcast(ReminderReceiver.REMIND)
        if (next == null) return alarms.cancel(alarm)
        planAlarm(context, alarms, next.atZone(zone).toInstant().toEpochMilli(), alarm)
    }

    private fun broadcast(action: String, habitId: Long? = null, date: LocalDate? = null): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(action)
        // Extras do not tell two pending intents apart, but the address does.
        if (habitId != null) intent.setData("habits:$habitId/$date".toUri())
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun builder(channel: String, date: LocalDate) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(context.getColor(R.color.ic_launcher_background))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(context, 0, openApp(context), PendingIntent.FLAG_IMMUTABLE))
        .addExtras(bundleOf(DATE to date.toString()))

    @SuppressLint("MissingPermission") // It is checked, but Lint does not know this way.
    private fun show(state: HabitsState, history: HabitHistory, date: LocalDate) {
        if (!notifications.areNotificationsEnabled()) return
        createChannels()
        val row = state.on(date).scheduled.find { it.id == history.habit.id } ?: return
        val notification = builder(REMINDERS, date).setContentTitle(row.name.isolated()).setContentText(texts.statusText(row))
        if (row.type != HabitType.AVOID) {
            notification.addAction(0, texts.getString(R.string.mark_done), broadcast(ReminderReceiver.DONE, row.id, date))
            if (row.goal == null) {
                notification.addAction(0, texts.getString(R.string.skip), broadcast(ReminderReceiver.SKIP, row.id, date))
            }
        }
        notification.addAction(0, texts.getString(R.string.in_an_hour), broadcast(ReminderReceiver.SNOOZE, row.id, date))
        notifications.notify(HABIT, row.id.toInt(), notification.build())
    }

    @SuppressLint("MissingPermission")
    private fun showSummary(date: LocalDate, rows: List<HabitRow>) {
        if (!notifications.areNotificationsEnabled()) return
        createChannels()
        val names = rows.joinToString { it.name.isolated() }
        val notification = builder(SUMMARY, date)
            .setContentTitle(texts.resources.getQuantityString(R.plurals.left_today, rows.size, rows.size))
            .setContentText(names)
            .setStyle(NotificationCompat.BigTextStyle().bigText(names))
        notifications.notify(SUMMARY, 0, notification.build())
    }

    fun remove(habitId: Long) = notifications.cancel(HABIT, habitId.toInt())

    /** Also when it was done in the app or in a widget. */
    private fun removeFinished(state: HabitsState) {
        val byId = state.histories.associateBy { it.habit.id.toInt() }
        for (shown in notifications.activeNotifications) {
            val date = shown.notification.extras.getString(DATE)?.let(LocalDate::parse) ?: continue
            val left = when (shown.tag) {
                HABIT -> byId[shown.id]?.let { !it.habit.archived && it.needsReminder(date) } == true
                SUMMARY -> state.on(date).scheduled.any { it.mark == DayMark.OPEN }
                else -> true
            }
            if (!left) notifications.cancel(shown.tag, shown.id)
        }
    }

    private fun createChannels() = notifications.createNotificationChannels(
        listOf(REMINDERS to R.string.reminders, SUMMARY to R.string.evening_summary).map { (id, name) ->
            NotificationChannel(id, texts.getString(name), NotificationManager.IMPORTANCE_DEFAULT)
        },
    )

    private companion object {
        const val NEXT = "next"
        const val SNOOZED = "snoozed"
        const val DATE = "habits.date"
        const val HABIT = "habit"
        const val REMINDERS = "reminders"
        const val SUMMARY = "summary"
    }
}

/** On time when that is allowed, also while the phone sleeps. */
fun planAlarm(context: Context, alarms: AlarmManager, time: Long, alarm: PendingIntent) {
    if (canBeExact(context)) {
        try {
            return alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarm)
        } catch (_: SecurityException) {
            // The permission was taken away just now.
        }
    }
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarm)
}

/** From Android 12 on, the user decides whether alarms may be on time. Otherwise they can be up to an hour late. */
fun canBeExact(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/** Returns to the app as it was left, like its icon does. */
fun openApp(context: Context): Intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))

/** What there is to say about a habit in one short line. */
fun Context.statusText(row: HabitRow): String {
    val locale = resources.configuration.locales[0]
    fun amount(value: Double) = formatAmount(value, locale)
    val goal = row.goal
    return when {
        row.limit != null -> limitText(row.limit)
        row.type == HabitType.AVOID ->
            if (row.amount > 0) resources.getQuantityString(R.plurals.happened, row.amount.toInt(), row.amount.toInt())
            else resources.getQuantityString(R.plurals.days_without, row.streak, row.streak)
        row.skipped -> getString(R.string.state_skipped)
        row.type == HabitType.CHECKLIST ->
            resources.getQuantityString(R.plurals.steps_of, row.target.toInt(), amount(row.amount), amount(row.target))
        row.type != HabitType.ONCE ->
            if (row.unit.isEmpty()) getString(R.string.amount_of, amount(row.amount), amount(row.target))
            else getString(R.string.amount_of_unit, amount(row.amount), amount(row.target), row.unit)
        goal != null -> getString(if (goal.unit == StreakUnit.MONTHS) R.string.goal_month else R.string.goal_week, goal.done, goal.target)
        row.streak == 0 -> getString(R.string.streak_none)
        else -> resources.getQuantityString(R.plurals.streak_days, row.streak, row.streak)
    }
}

/** For the alarms, the buttons of a reminder, and everything after which alarms must be planned again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as HabitsApplication
        val pending = goAsync()
        app.scope.launch {
            try {
                if (intent.action == DONE || intent.action == SKIP || intent.action == SNOOZE) record(app, intent)
                app.timer.check()
                app.refresh(app.currentState())
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun record(app: HabitsApplication, intent: Intent) {
        val (id, day) = intent.data?.schemeSpecificPart?.split("/") ?: return
        val habitId = id.toLong()
        val date = LocalDate.parse(day)
        if (intent.action == SNOOZE) return app.snooze(habitId, date)
        // It may have been finished elsewhere in the meantime.
        val row = app.currentState().on(date).scheduled.find { it.id == habitId && !it.done && !it.skipped }
        if (row != null) {
            val entry = if (intent.action == DONE) row.full else DayEntry.Skipped
            app.database.habitDao().setEntry(habitId, date, entry)
        }
        ReminderScheduler(app).remove(habitId)
    }

    companion object {
        const val REMIND = "com.example.habits.REMIND"
        const val NEW_DAY = "com.example.habits.NEW_DAY"
        const val DONE = "com.example.habits.DONE"
        const val SKIP = "com.example.habits.SKIP"
        const val SNOOZE = "com.example.habits.SNOOZE"
        const val TIMER_OVER = "com.example.habits.TIMER_OVER"
    }
}
