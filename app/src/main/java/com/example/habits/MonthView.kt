package com.example.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * A calendar page in the chosen calendar, for the month of [shown]. Months after [last] cannot be opened.
 *
 * @param day draws one day, using the modifier it is given
 */
@Composable
fun MonthView(
    shown: LocalDate,
    last: LocalDate,
    onShow: (LocalDate) -> Unit,
    day: @Composable (date: LocalDate, modifier: Modifier) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val calendar = LocalAppSettings.current.calendar
    val firstDay = firstDayOfWeek()
    val month = calendar.monthStart(shown)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                rememberFormatter("LLLLyyyy").format(month),
                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = { onShow(calendar.previousMonth(month)) }) {
                Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.previous_month))
            }
            IconButton(onClick = { onShow(calendar.nextMonth(month)) }, enabled = month < calendar.monthStart(last)) {
                Icon(painterResource(R.drawable.ic_next), stringResource(R.string.next_month))
            }
        }
        // Each day announces its full date, so the column headings are only visual.
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clearAndSetSemantics {}) {
            weekFrom(firstDay).forEach { weekday ->
                Text(
                    weekday.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        monthWeeks(month, firstDay, calendar).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    val cell = Modifier.weight(1f).height(48.dp)
                    if (date == null) Spacer(cell) else day(date, cell)
                }
            }
        }
    }
}

/** Chooses a day from [first] to [last]. The picker of the Material library only knows the Gregorian calendar. */
@Composable
fun DateDialog(date: LocalDate, today: LocalDate, first: LocalDate, last: LocalDate, onChoose: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val calendar = LocalAppSettings.current.calendar
    val fullDate = rememberFormatter(FULL_DATE)
    var selected by rememberSaveable { mutableStateOf(date) }
    var shown by rememberSaveable { mutableStateOf(date) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(rememberFormatter(MEDIUM_DATE).format(selected)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MonthView(shown, last, onShow = { shown = it }) { day, modifier ->
                    PickerDay(
                        number = calendar.dayOfMonth(day),
                        description = fullDate.format(day),
                        selected = day == selected,
                        isToday = day == today,
                        enabled = day in first..last,
                        onClick = { selected = day },
                        modifier = modifier,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { shown = (1..12).fold(shown) { month, _ -> calendar.previousMonth(month) } }) {
                        Text(stringResource(R.string.year_earlier))
                    }
                    TextButton(
                        onClick = { shown = minOf(last, (1..12).fold(shown) { month, _ -> calendar.nextMonth(month) }) },
                        enabled = calendar.monthStart(shown) < calendar.monthStart(last),
                    ) {
                        Text(stringResource(R.string.year_later))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onChoose(selected) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PickerDay(
    number: Int,
    description: String,
    selected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(CircleShape)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(if (selected) colors.primary else Color.Transparent, CircleShape)
                .then(if (isToday) Modifier.border(1.5.dp, colors.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                amountText(number.toDouble()),
                modifier = Modifier.clearAndSetSemantics {},
                color = when {
                    selected -> colors.onPrimary
                    enabled -> colors.onSurface
                    else -> colors.onSurfaceVariant.copy(alpha = 0.55f)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
