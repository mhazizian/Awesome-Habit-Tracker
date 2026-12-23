package com.example.habits

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle

/** With 12 or 24 hours, as set on the phone. */
@Composable
fun timeText(time: LocalTime): String {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm")
    return remember(pattern, locale) { DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)) }.format(time)
}

/** Such as "08:30, Mon, Wed". */
@Composable
fun reminderText(reminder: Reminder): String {
    if (reminder.weekdays.size == 7) return timeText(reminder.time)
    val locale = LocalConfiguration.current.locales[0]
    val days = weekFrom(firstDayOfWeek()).filter { it in reminder.weekdays }
    return (listOf(timeText(reminder.time)) + days.map { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) }).joinToString()
}

@Composable
fun ReminderPicker(reminders: List<Reminder>, onChange: (List<Reminder>) -> Unit) {
    /** The one in the dialog, or null for a new one. */
    var editing by rememberSaveable { mutableStateOf<Reminder?>(null) }
    var open by rememberSaveable { mutableStateOf(false) }
    val askPermission = rememberPermissionRequest()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.reminders_optional), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (reminder in reminders) {
                TimeButton(reminderText(reminder)) {
                    editing = reminder
                    open = true
                }
            }
            TextButton(onClick = { editing = null; open = true }) { Text(stringResource(R.string.add_reminder)) }
        }
        if (reminders.isNotEmpty()) {
            Help(stringResource(R.string.reminder_help))
            ReminderProblems()
        }
    }
    if (open) {
        val old = editing
        TimeDialog(
            title = stringResource(R.string.reminder),
            time = old?.time ?: LocalTime.of(9, 0),
            weekdays = old?.weekdays ?: DayOfWeek.entries.toSet(),
            onSave = { time, weekdays ->
                // Two at the same time would be one.
                onChange((reminders.filter { it != old && it.time != time } + Reminder(old?.habitId ?: 0, time, weekdays)).sortedBy { it.time })
                open = false
                askPermission()
            },
            onRemove = old?.let { { onChange(reminders - it); open = false } },
            onDismiss = { open = false },
        )
    }
}

/** The switch and the time of the evening summary, for Settings. */
@Composable
fun SummaryPicker(time: LocalTime?, onChange: (LocalTime?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val askPermission = rememberPermissionRequest()
    Column(Modifier.padding(bottom = if (time == null) 0.dp else 18.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(time != null, role = Role.Switch) {
                    onChange(if (it) LocalTime.of(21, 0) else null)
                    if (it) askPermission()
                }
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.evening_summary), style = MaterialTheme.typography.bodyLarge)
                Help(stringResource(R.string.evening_summary_help))
            }
            Switch(checked = time != null, onCheckedChange = null)
        }
        if (time != null) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                TimeButton(timeText(time)) { open = true }
                ReminderProblems()
            }
        }
    }
    if (open && time != null) {
        TimeDialog(
            title = stringResource(R.string.evening_summary),
            time = time,
            weekdays = null,
            onSave = { new, _ -> onChange(new); open = false },
            onRemove = null,
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun TimeButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(text)
    }
}

/** @param weekdays null when it is for every day anyway */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    title: String,
    time: LocalTime,
    weekdays: Set<DayOfWeek>?,
    onSave: (LocalTime, Set<DayOfWeek>) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    var days by rememberSaveable { mutableStateOf(weekdays.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state)
                if (weekdays != null) WeekdayPicker(days, onChange = { days = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(LocalTime.of(state.hour, state.minute), days) },
                enabled = weekdays == null || days.isNotEmpty(),
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            if (onRemove != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove_end)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Asks for notifications where Android wants that, from version 13 on. Does nothing once they are allowed. */
@Composable
fun rememberPermissionRequest(): () -> Unit {
    val context = LocalContext.current
    // The answer is noticed when the dialog closes, because the screen is resumed then.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Says when reminders cannot be shown, or not on time, with a way to change that. */
@Composable
fun ReminderProblems() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(true) }
    var exact by remember { mutableStateOf(true) }
    LifecycleResumeEffect(context) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        exact = canBeExact(context)
        onPauseOrDispose {}
    }
    if (!allowed) {
        FormError(stringResource(R.string.notifications_off))
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
        ) {
            Text(stringResource(R.string.open_phone_settings))
        }
    } else if (!exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Help(stringResource(R.string.reminders_late))
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
                )
            },
        ) {
            Text(stringResource(R.string.allow_on_time))
        }
    }
}
