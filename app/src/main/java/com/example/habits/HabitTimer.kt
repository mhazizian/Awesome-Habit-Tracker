package com.example.habits

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Units of an amount that a timer can fill in. [decimals] is as precise as anyone would type it. */
enum class TimeUnit(val millis: Long, val decimals: Int, private vararg val names: String) {
    SECONDS(1_000, 0, "s", "sec", "secs", "second", "seconds", "ثانیه"),
    MINUTES(60_000, 1, "min", "mins", "minute", "minutes", "دقیقه"),
    HOURS(3_600_000, 2, "h", "hr", "hrs", "hour", "hours", "ساعت"), ;

    fun amount(millis: Long): Double = (millis.toDouble() / this.millis).toBigDecimal().setScale(decimals, java.math.RoundingMode.HALF_UP).toDouble()

    fun millis(amount: Double): Long = (amount * millis).toLong()

    companion object {
        /** The unit is the user's own text, so it is recognised by its name. */
        fun of(unit: String): TimeUnit? = unit.trim().trimEnd('.').lowercase(Locale.ROOT).let { name -> entries.find { name in it.names } }
    }
}

/** What a timer can fill in, or null when the habit is not measured in time. */
val HabitRow.timeUnit get() = if (type == HabitType.AMOUNT) TimeUnit.of(unit) else null

/**
 * A stopwatch or, with a [length] in milliseconds, a countdown.
 *
 * @param date the day that the time is added to, also when it ends after midnight
 * @param collected milliseconds from before the last break
 * @param since when it was last started, or null while it is stopped
 */
data class HabitTimer(
    val habitId: Long,
    val date: LocalDate,
    val name: String,
    val unit: String,
    val length: Long?,
    val collected: Long = 0,
    val since: Long? = null,
) {
    /** The clock of the phone may be set back in between. */
    fun elapsed(now: Long): Long =
        (collected + (since?.let { (now - it).coerceAtLeast(0) } ?: 0)).let { if (length == null) it else minOf(it, length) }

    fun isOver(now: Long) = length != null && elapsed(now) >= length

    fun shown(now: Long) = if (length == null) elapsed(now) else length - elapsed(now)

    fun amount(now: Long): Double = TimeUnit.of(unit)?.amount(elapsed(now)) ?: 0.0
}

/** Such as "4:05" or "1:04:05". The last second of a countdown is shown as 1, not as 0. */
fun clockText(millis: Long, countdown: Boolean, locale: Locale): String {
    val seconds = if (countdown) (millis + 999) / 1000 else millis / 1000
    return if (seconds < 3600) String.format(locale, "%d:%02d", seconds / 60, seconds % 60)
    else String.format(locale, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

/**
 * The one timer. Only the moment it was started is stored, so it goes on when the app is closed or the phone restarts.
 * There must be only one of this, so that everything sees a change.
 */
class HabitTimerStore(private val app: HabitsApplication) {
    private val preferences = app.getSharedPreferences("timer", Context.MODE_PRIVATE)
    private val notifications = NotificationManagerCompat.from(app)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val lock = Mutex()
    private val current = MutableStateFlow(load())
    val state: StateFlow<HabitTimer?> = current.asStateFlow()

    private fun load(): HabitTimer? = with(preferences) {
        if (!contains("habit")) return null
        HabitTimer(
            habitId = getLong("habit", 0),
            date = LocalDate.ofEpochDay(getLong("date", 0)),
            name = getString("name", "").orEmpty(),
            unit = getString("unit", "").orEmpty(),
            length = getLong("length", 0).takeIf { it > 0 },
            collected = getLong("collected", 0),
            since = getLong("since", 0).takeIf { it > 0 },
        )
    }

    private fun save(timer: HabitTimer?) {
        current.value = timer
        preferences.edit {
            clear()
            if (timer != null) {
                putLong("habit", timer.habitId)
                putLong("date", timer.date.toEpochDay())
                putString("name", timer.name)
                putString("unit", timer.unit)
                putLong("length", timer.length ?: 0)
                putLong("collected", timer.collected)
                putLong("since", timer.since ?: 0)
            }
        }
        announce()
    }

    /** Does nothing while there is another one. */
    fun start(row: HabitRow, date: LocalDate, length: Long?) {
        if (current.value == null) save(HabitTimer(row.id, date, row.name, row.unit, length, since = System.currentTimeMillis()))
    }

    fun stop() {
        val timer = current.value ?: return
        save(timer.copy(collected = timer.elapsed(System.currentTimeMillis()), since = null))
    }

    fun goOn() {
        val timer = current.value ?: return
        if (timer.since == null) save(timer.copy(since = System.currentTimeMillis()))
    }

    fun discard() {
        if (current.value != null) save(null)
    }

    /** Adds the time to the habit, unless it was deleted in the meantime. */
    suspend fun record() = lock.withLock { recordLocked() }

    private suspend fun recordLocked(): Pair<HabitTimer, Double>? {
        val timer = current.value ?: return null
        val amount = timer.amount(System.currentTimeMillis())
        val dao = app.database.habitDao()
        val habit = dao.habits().first().find { it.id == timer.habitId }
        if (habit != null && amount > 0) {
            dao.addAmount(habit.id, timer.date, amount, dao.completion(habit.id, timer.date)?.target ?: habit.target)
        }
        save(null)
        return if (habit == null) null else timer to amount
    }

    /** Records a countdown that is over. Otherwise plans the alarm again, which is lost when the phone restarts. */
    suspend fun check() = lock.withLock {
        val timer = current.value ?: return@withLock
        if (timer.isOver(System.currentTimeMillis())) recordLocked()?.let { (ended, amount) -> showEnd(ended, amount) } else announce()
    }

    private fun announce() {
        val timer = current.value
        val alarm = PendingIntent.getBroadcast(
            app, 0, Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.TIMER_OVER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val since = timer?.since
        if (since == null) {
            alarms.cancel(alarm)
            notifications.cancel(RUNNING, 0)
            return
        }
        val now = System.currentTimeMillis()
        if (timer.length == null) alarms.cancel(alarm) else planAlarm(app, alarms, now + timer.shown(now), alarm)
        showRunning(timer, now)
    }

    private fun builder(channel: String) = NotificationCompat.Builder(app, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(app.getColor(R.color.ic_launcher_background))
        .setContentIntent(PendingIntent.getActivity(app, 0, openApp(app), PendingIntent.FLAG_IMMUTABLE))

    /** Android itself counts in the notification, so nothing has to run for it. */
    @SuppressLint("MissingPermission")
    private fun showRunning(timer: HabitTimer, now: Long) {
        if (!notifications.areNotificationsEnabled()) return
        createChannels()
        val notification = builder(RUNNING)
            .setContentTitle(timer.name.isolated())
            .setContentText(app.inAppLanguage().getString(if (timer.length == null) R.string.stopwatch else R.string.countdown))
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setUsesChronometer(true)
            .setShowWhen(true)
        if (timer.length == null) notification.setWhen(now - timer.elapsed(now))
        else notification.setChronometerCountDown(true).setWhen(now + timer.shown(now))
        notifications.notify(RUNNING, 0, notification.build())
    }

    @SuppressLint("MissingPermission")
    private fun showEnd(timer: HabitTimer, amount: Double) {
        if (!notifications.areNotificationsEnabled()) return
        createChannels()
        val texts = app.inAppLanguage()
        val added = texts.getString(R.string.with_unit, formatAmount(amount, texts.resources.configuration.locales[0]), timer.unit)
        val notification = builder(OVER)
            .setContentTitle(texts.getString(R.string.time_is_up, timer.name.isolated()))
            .setContentText(texts.getString(R.string.time_added, added))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
        notifications.notify(OVER, 0, notification.build())
    }

    private fun createChannels() {
        val texts = app.inAppLanguage()
        notifications.createNotificationChannels(
            listOf(
                NotificationChannel(RUNNING, texts.getString(R.string.timer_running), NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(OVER, texts.getString(R.string.countdown_over), NotificationManager.IMPORTANCE_HIGH),
            ),
        )
    }

    private companion object {
        const val RUNNING = "timer"
        const val OVER = "timer_over"
    }
}
