package com.example.habits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.ceil
import kotlinx.coroutines.delay

class TimerActions(
    /** With a length in milliseconds for a countdown. */
    val start: (length: Long?) -> Unit,
    val stop: () -> Unit,
    val goOn: () -> Unit,
    val record: () -> Unit,
    val discard: () -> Unit,
)

/** The time now, renewed often enough for a clock with seconds while [timer] runs. */
@Composable
private fun rememberNow(timer: HabitTimer): Long {
    var now by remember(timer) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (timer.since != null) {
            now = System.currentTimeMillis()
            // Just after the next change of the seconds.
            delay(1000 - timer.elapsed(now) % 1000 + 5)
        }
    }
    return now
}

/**
 * Starts and shows the timer.
 *
 * @param row the habit to start it for
 * @param timer the running one, which may be for another habit
 */
@Composable
fun TimerScreen(row: HabitRow?, timer: HabitTimer?, actions: TimerActions, onBack: () -> Unit) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text(
                    (timer?.name ?: row?.name.orEmpty()).isolated(),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (timer != null) Running(timer, actions) else if (row != null) Start(row, actions.start)
            }
        }
    }
}

@Composable
private fun Start(row: HabitRow, onStart: (Long?) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val askPermission = rememberPermissionRequest()
    var countdown by rememberSaveable { mutableStateOf(false) }
    // What is left of the target, in whole minutes.
    val left = row.timeUnit?.millis(row.target - row.amount)?.let { ceil(it / 60_000.0) }?.takeIf { it >= 1 } ?: 25.0
    var minutes by rememberSaveable { mutableStateOf(editableAmount(left, locale)) }
    val length = parseAmount(minutes, wholeOnly = false)?.let(TimeUnit.MINUTES::millis)?.takeIf { it in 1_000..86_400_000 }

    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HabitsChip(stringResource(R.string.stopwatch), !countdown) { countdown = false }
        HabitsChip(stringResource(R.string.countdown), countdown) { countdown = true }
    }
    if (countdown) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = minutes,
                onValueChange = { minutes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.minutes)) },
                isError = length == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                singleLine = true,
            )
            if (length == null) FormError(stringResource(R.string.countdown_limits)) else Help(stringResource(R.string.countdown_help))
            ReminderProblems()
        }
    } else {
        Help(stringResource(R.string.stopwatch_help))
    }
    Button(
        onClick = {
            askPermission()
            onStart(if (countdown) length else null)
        },
        enabled = !countdown || length != null,
    ) {
        Text(stringResource(R.string.start))
    }
}

@Composable
private fun Running(timer: HabitTimer, actions: TimerActions) {
    val locale = LocalConfiguration.current.locales[0]
    val now = rememberNow(timer)
    val amount = timer.amount(now)
    Text(
        clockText(timer.shown(now), timer.length != null, locale),
        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
    )
    Help(
        stringResource(if (timer.length == null) R.string.stopwatch else R.string.countdown) +
            if (timer.since == null) " · " + stringResource(R.string.timer_stopped) else "",
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(onClick = actions.record, enabled = amount > 0) {
            Text(stringResource(R.string.add_time, stringResource(R.string.with_unit, amountText(amount), timer.unit)))
        }
        OutlinedButton(onClick = if (timer.since == null) actions.goOn else actions.stop) {
            Text(stringResource(if (timer.since == null) R.string.go_on else R.string.take_break))
        }
        TextButton(onClick = actions.discard) { Text(stringResource(R.string.discard)) }
    }
    Help(stringResource(R.string.timer_goes_on))
}

/** On the Today screen, to get back to the timer. */
@Composable
fun TimerBanner(timer: HabitTimer, onOpen: () -> Unit) {
    val now = rememberNow(timer)
    HorizontalDivider()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_timer), onClick = onOpen)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(timer.name.isolated(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            clockText(timer.shown(now), timer.length != null, LocalConfiguration.current.locales[0]),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        )
        Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@PreviewLightDark
@Composable
private fun TimerScreenPreview() {
    HabitsTheme {
        TimerScreen(
            row = null,
            timer = HabitTimer(1, LocalDate.of(2026, 12, 23), "Study", "minutes", 1_500_000, collected = 754_000),
            actions = TimerActions({}, {}, {}, {}, {}),
            onBack = {},
        )
    }
}
