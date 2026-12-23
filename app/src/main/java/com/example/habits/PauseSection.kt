package com.example.habits

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.LocalDate

class PauseActions(val add: (Pause) -> Unit, val remove: (Pause) -> Unit, val end: (Pause) -> Unit)

/** Such as "Dec 23, 2026 – Jan 2, 2027". */
@Composable
private fun pauseText(pause: Pause): String {
    val formatter = rememberFormatter(MEDIUM_DATE)
    val start = formatter.format(pause.start)
    return when (pause.end) {
        null -> stringResource(R.string.date_since, start)
        pause.start -> start
        else -> stringResource(R.string.date_range, start, formatter.format(pause.end))
    }
}

/** Plans, ends and lists pauses, as a part of the settings page. */
@Composable
fun PauseSection(pauses: List<Pause>, today: LocalDate, actions: PauseActions) {
    var adding by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            SectionTitle(stringResource(R.string.pause_everything))
            Help(stringResource(R.string.pause_help))
        }
        for (pause in pauses.sortedByDescending { it.start }) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(pauseText(pause), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (today in pause) TextButton(onClick = { actions.end(pause) }) { Text(stringResource(R.string.end_pause)) }
                else TextButton(onClick = { actions.remove(pause) }) { Text(stringResource(R.string.remove_end)) }
            }
        }
        TextButton(onClick = { adding = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text(stringResource(R.string.add_pause)) }
    }
    if (adding) {
        PauseDialog(today, onSave = { actions.add(it); adding = false }, onDismiss = { adding = false })
    }
}

private enum class PauseDate { FIRST, LAST }

/** The first day may be in the past, for when the user was ill and only thinks of it later. */
@Composable
private fun PauseDialog(today: LocalDate, onSave: (Pause) -> Unit, onDismiss: () -> Unit) {
    var start by rememberSaveable { mutableStateOf(today) }
    var end by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var choosing by rememberSaveable { mutableStateOf<PauseDate?>(null) }
    val last = today.plusYears(2)
    when (choosing) {
        PauseDate.FIRST -> DateDialog(
            date = start, today = today, first = LocalDate.MIN, last = last,
            onChoose = {
                start = it
                end = end?.let { end -> maxOf(end, it) }
                choosing = null
            },
            onDismiss = { choosing = null },
        )
        PauseDate.LAST -> DateDialog(
            date = end ?: maxOf(start, today).plusDays(6), today = today, first = start, last = last.plusMonths(1),
            onChoose = {
                end = it
                choosing = null
            },
            onDismiss = { choosing = null },
        )
        null -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.pause_everything)) },
            text = {
                val formatter = rememberFormatter(MEDIUM_DATE)
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DateField(R.string.first_day, formatter.format(start)) { choosing = PauseDate.FIRST }
                    DateField(
                        R.string.last_day,
                        end?.let(formatter::format) ?: stringResource(R.string.until_i_end_it),
                        onRemove = { end = null }.takeIf { end != null },
                    ) { choosing = PauseDate.LAST }
                }
            },
            confirmButton = { TextButton(onClick = { onSave(Pause(start, end)) }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun DateField(@StringRes label: Int, date: String, onRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    Column {
        Text(stringResource(label), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(date)
            }
            if (onRemove != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove_end)) }
        }
    }
}

/** On the Today screen, so that a forgotten pause is noticed. */
@Composable
fun PauseBanner(pause: Pause, onEnd: (() -> Unit)?) {
    val end = pause.end
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (end == null) stringResource(R.string.paused)
            else stringResource(R.string.paused_until, rememberFormatter(MEDIUM_DATE).format(end)),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (onEnd != null) TextButton(onClick = onEnd) { Text(stringResource(R.string.end_pause)) }
    }
}
