package com.example.habits

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.text.util.LocalePreferences
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/**
 * Adds a habit, or edits [habit] when there is one.
 *
 * @param categories the names in use, offered for choosing
 * @param category filled in for a new habit
 * @param typeLocked when something is recorded already, which would mean something else for another type
 */
@Composable
fun HabitFormScreen(
    habit: Habit?,
    today: LocalDate,
    categories: List<String>,
    category: String,
    typeLocked: Boolean,
    onSave: (Habit) -> Unit,
    onCancel: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var name by rememberSaveable { mutableStateOf(habit?.name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(habit?.type ?: HabitType.ONCE) }
    var target by rememberSaveable {
        mutableStateOf(habit?.takeIf { it.hasTarget }?.let { editableAmount(it.target, locale) }.orEmpty())
    }
    var unit by rememberSaveable { mutableStateOf(habit?.unit.orEmpty()) }
    var weekdays by rememberSaveable { mutableStateOf(habit?.weekdays ?: DayOfWeek.entries.toSet()) }
    var startDate by rememberSaveable { mutableStateOf(habit?.createdOn ?: today) }
    var color by rememberSaveable { mutableStateOf(habit?.color ?: HabitColor.SAFFRON) }
    var group by rememberSaveable { mutableStateOf(habit?.category ?: category) }
    val nameFocus = remember { FocusRequester() }
    // When editing, the change may only concern the days, so the keyboard stays closed.
    LaunchedEffect(Unit) { if (habit == null) nameFocus.requestFocus() }

    val draft = (habit ?: Habit(name = "", weekdays = weekdays, createdOn = startDate)).copy(
        name = name,
        type = type,
        createdOn = startDate,
        color = color,
        category = group,
    )
    val amount = parseAmount(target, wholeOnly = type == HabitType.COUNT)?.takeIf { it > 0 }
    // A habit to avoid counts every day, and has nothing to reach.
    val result = when (type) {
        HabitType.ONCE -> draft.copy(weekdays = weekdays, target = 1.0, unit = "")
        HabitType.AVOID -> draft.copy(weekdays = DayOfWeek.entries.toSet(), target = 1.0, unit = "")
        HabitType.COUNT, HabitType.AMOUNT -> amount?.let { draft.copy(weekdays = weekdays, target = it, unit = unit) }
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                stringResource(if (habit == null) R.string.add_habit else R.string.edit_habit),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            FormTextField(name, { name = it }, R.string.habit_name, Modifier.fillMaxWidth().focusRequester(nameFocus))
            TypePicker(type, typeLocked, onChange = { type = it })
            if (type == HabitType.COUNT || type == HabitType.AMOUNT) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FormTextField(
                            target,
                            { target = it },
                            R.string.target,
                            Modifier.weight(1f),
                            keyboardType = if (type == HabitType.COUNT) KeyboardType.Number else KeyboardType.Decimal,
                            isError = target.isNotEmpty() && amount == null,
                        )
                        FormTextField(
                            unit,
                            { unit = it },
                            if (type == HabitType.COUNT) R.string.unit_count else R.string.unit_amount,
                            Modifier.weight(1.4f),
                            capitalization = KeyboardCapitalization.None,
                        )
                    }
                    Help(stringResource(if (habit?.hasTarget == true) R.string.target_from_today else R.string.target_help))
                }
            }
            if (type != HabitType.AVOID) {
                WeekdayPicker(weekdays, onChange = { weekdays = it })
                if (habit != null && weekdays != habit.weekdays) Help(stringResource(R.string.habit_days_from_today))
            }
            StartDatePicker(startDate, today, type, onChange = { startDate = it })
            ColorPicker(color, onChange = { color = it })
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FormTextField(group, { group = it }, R.string.category_optional, Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (existing in categories) {
                        HabitsChip(existing, existing == group) { group = if (existing == group) "" else existing }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = { result?.let(onSave) },
                    enabled = name.isNotBlank() && weekdays.isNotEmpty() && result != null,
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

private val Habit.hasTarget get() = type == HabitType.COUNT || type == HabitType.AMOUNT

@Composable
private fun Help(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun FormTextField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes label: Int,
    modifier: Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        label = { Text(stringResource(label)) },
        isError = isError,
        keyboardOptions = KeyboardOptions(capitalization, keyboardType = keyboardType, imeAction = ImeAction.Done),
        singleLine = true,
    )
}

/** A chip to choose with, outlined like the text fields. */
@Composable
fun HabitsChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}

@Composable
private fun TypePicker(selected: HabitType, locked: Boolean, onChange: (HabitType) -> Unit) {
    Column(Modifier.selectableGroup()) {
        Text(stringResource(R.string.habit_type), style = MaterialTheme.typography.titleSmall)
        if (locked) Help(stringResource(R.string.type_locked))
        for (type in if (locked) listOf(selected) else HabitType.entries) {
            val (name, help) = when (type) {
                HabitType.ONCE -> R.string.type_once to R.string.type_once_help
                HabitType.COUNT -> R.string.type_count to R.string.type_count_help
                HabitType.AMOUNT -> R.string.type_amount to R.string.type_amount_help
                HabitType.AVOID -> R.string.type_avoid to R.string.type_avoid_help
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(type == selected, enabled = !locked, role = Role.RadioButton) { onChange(type) }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = type == selected, onClick = null, enabled = !locked)
                Column {
                    Text(stringResource(name), style = MaterialTheme.typography.bodyLarge)
                    Help(stringResource(help))
                }
            }
        }
    }
}

@Composable
private fun ColorPicker(selected: HabitColor, onChange: (HabitColor) -> Unit) {
    val dark = isSystemInDarkTheme()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.color), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 5) {
            for (color in HabitColor.entries) {
                val name = stringResource(colorName(color))
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .selectable(color == selected, role = Role.RadioButton) { onChange(color) }
                        .semantics { contentDescription = name }
                        .padding(6.dp)
                        .background(if (dark) color.dark else color.light, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (color == selected) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = if (dark) MaterialTheme.colorScheme.background else Color.White,
                        )
                    }
                }
            }
        }
    }
}

@StringRes
private fun colorName(color: HabitColor) = when (color) {
    HabitColor.SAFFRON -> R.string.color_saffron
    HabitColor.RED -> R.string.color_red
    HabitColor.PINK -> R.string.color_pink
    HabitColor.PURPLE -> R.string.color_purple
    HabitColor.INDIGO -> R.string.color_indigo
    HabitColor.BLUE -> R.string.color_blue
    HabitColor.TEAL -> R.string.color_teal
    HabitColor.GREEN -> R.string.color_green
    HabitColor.OLIVE -> R.string.color_olive
    HabitColor.GREY -> R.string.color_grey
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDatePicker(date: LocalDate, today: LocalDate, type: HabitType, onChange: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.start_date), style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = { open = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text(mediumDate(date, locale))
        }
        Text(
            stringResource(if (type == HabitType.AVOID) R.string.start_date_help_avoid else R.string.start_date_help),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.toUtcMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toUtcMillis()
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onChange(utcMillisToDate(it)) }
                        open = false
                    },
                    enabled = state.selectedDateMillis != null,
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        ) {
            DatePicker(state)
        }
    }
}

// The date picker works with midnight UTC whatever the phone's time zone, so these must not use the local zone.
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun utcMillisToDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

fun mediumDate(date: LocalDate, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)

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
        HabitFormScreen(null, LocalDate.of(2026, 12, 23), listOf("Health", "Work"), "Health", false, onSave = {}, onCancel = {})
    }
}
