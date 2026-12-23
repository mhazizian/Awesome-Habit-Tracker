package com.example.habits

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.text.util.LocalePreferences
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Adds a habit, or edits [habit] when there is one. */
@Composable
fun HabitFormScreen(
    habit: Habit?,
    onSave: (name: String, weekdays: Set<DayOfWeek>) -> Unit,
    onCancel: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(habit?.name.orEmpty()) }
    var weekdays by rememberSaveable { mutableStateOf(habit?.weekdays ?: DayOfWeek.entries.toSet()) }
    val nameFocus = remember { FocusRequester() }
    // When editing, the change may only concern the days, so the keyboard stays closed.
    LaunchedEffect(Unit) { if (habit == null) nameFocus.requestFocus() }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                stringResource(if (habit == null) R.string.add_habit else R.string.edit_habit),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
                label = { Text(stringResource(R.string.habit_name)) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                singleLine = true,
            )
            WeekdayPicker(weekdays, onChange = { weekdays = it })
            if (habit != null && weekdays != habit.weekdays) {
                Text(
                    stringResource(R.string.habit_days_from_today),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Button(onClick = { onSave(name, weekdays) }, enabled = name.isNotBlank() && weekdays.isNotEmpty()) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
private fun WeekdayPicker(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.habit_days), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            weekFrom(firstDayOfWeek(locale)).forEach { day ->
                val fullName = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                FilterChip(
                    selected = day in selected,
                    onClick = { onChange(if (day in selected) selected - day else selected + day) },
                    label = {
                        Text(
                            day.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                            modifier = Modifier.semantics { contentDescription = fullName },
                        )
                    },
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = day in selected,
                        borderColor = MaterialTheme.colorScheme.outline,
                    ),
                )
            }
        }
        if (selected.isEmpty()) {
            Text(
                stringResource(R.string.habit_days_required),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

fun weekFrom(first: DayOfWeek): List<DayOfWeek> = List(7) { first.plus(it.toLong()) }

/** Follows the phone's regional setting. The library names days "mon", "tue" and so on. */
fun firstDayOfWeek(locale: Locale): DayOfWeek {
    val name = LocalePreferences.getFirstDayOfWeek(locale)
    return DayOfWeek.entries.firstOrNull { name.isNotEmpty() && it.name.startsWith(name, ignoreCase = true) }
        ?: DayOfWeek.MONDAY
}

@Preview
@Composable
private fun HabitFormScreenPreview() {
    HabitsTheme {
        HabitFormScreen(habit = null, onSave = { _, _ -> }, onCancel = {})
    }
}
