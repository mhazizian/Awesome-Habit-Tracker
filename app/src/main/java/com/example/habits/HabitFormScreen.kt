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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.res.pluralStringResource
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Adds a habit, or edits [habit] when there is one.
 *
 * @param categories the names in use with their colours, offered for choosing
 * @param category filled in for a new habit
 * @param typeLocked when something is recorded already, which would mean something else for another type
 */
@Composable
fun HabitFormScreen(
    habit: Habit?,
    today: LocalDate,
    categories: Map<String, HabitColor>,
    category: String,
    typeLocked: Boolean,
    reminders: List<Reminder>,
    /** Higher than the number of any step that was ever checked. */
    nextStepId: Long,
    onSave: (habit: Habit, categoryColor: HabitColor?, reminders: List<Reminder>) -> Unit,
    onCancel: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var name by rememberSaveable { mutableStateOf(habit?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(habit?.description.orEmpty()) }
    var dayPart by rememberSaveable { mutableStateOf(habit?.dayPart ?: DayPart.ANY) }
    var type by rememberSaveable { mutableStateOf(habit?.type ?: HabitType.ONCE) }
    var target by rememberSaveable {
        mutableStateOf(habit?.takeIf { it.hasTarget }?.let { editableAmount(it.target, locale) }.orEmpty())
    }
    var unit by rememberSaveable { mutableStateOf(habit?.unit.orEmpty()) }
    var steps by rememberSaveable { mutableStateOf(habit?.steps?.ifEmpty { null } ?: listOf(Step(nextStepId, ""))) }
    var goalPeriod by rememberSaveable { mutableStateOf(habit?.takeIf { it.goal > 0 }?.goalPeriod) }
    var goal by rememberSaveable { mutableStateOf(habit?.goal?.takeIf { it > 0 }?.let { editableAmount(it, locale) }.orEmpty()) }
    var limitPeriod by rememberSaveable { mutableStateOf(habit?.takeIf { it.maxTimes > 0 }?.limitPeriod) }
    var maxTimes by rememberSaveable { mutableStateOf(editableAmount((habit?.maxTimes?.takeIf { it > 0 } ?: 3).toDouble(), locale)) }
    var weekdays by rememberSaveable { mutableStateOf(habit?.weekdays ?: DayOfWeek.entries.toSet()) }
    val before = habit?.pattern ?: Pattern()
    var rhythm by rememberSaveable { mutableStateOf(before.rhythm) }
    // One for each rhythm, so that looking at another one loses nothing.
    var interval by rememberSaveable { mutableStateOf(timesText(before, Rhythm.INTERVAL, 2, locale)) }
    var perWeek by rememberSaveable { mutableStateOf(timesText(before, Rhythm.PER_WEEK, 3, locale)) }
    var perMonth by rememberSaveable { mutableStateOf(timesText(before, Rhythm.PER_MONTH, 4, locale)) }
    var monthDays by rememberSaveable { mutableStateOf(before.monthDays) }
    var endDate by rememberSaveable { mutableStateOf(before.endsOn) }
    var startDate by rememberSaveable { mutableStateOf(habit?.createdOn ?: today) }
    var chosenReminders by rememberSaveable { mutableStateOf(reminders) }
    var group by rememberSaveable { mutableStateOf(habit?.category ?: category) }
    /** Null until the user chooses one for the category. */
    var chosenColor by rememberSaveable { mutableStateOf<HabitColor?>(null) }
    val color = chosenColor ?: categories[group.trim()] ?: unusedColor(categories.values)
    val nameFocus = remember { FocusRequester() }
    // When editing, the change may only concern the days, so the keyboard stays closed.
    LaunchedEffect(Unit) { if (habit == null) nameFocus.requestFocus() }

    val draft = (habit ?: Habit(name = "", weekdays = weekdays, createdOn = startDate)).copy(
        name = name,
        description = description,
        dayPart = dayPart,
        type = type,
        createdOn = startDate,
        category = group,
        steps = emptyList(),
        maxTimes = 0,
    )
    val namedSteps = steps.map { it.copy(name = it.name.trim()) }.filter { it.name.isNotEmpty() }
    val goalAmount = if (goalPeriod == null || type == HabitType.AVOID) 0.0
    else parseAmount(goal, wholeOnly = type != HabitType.AMOUNT)?.takeIf { it > 0 }
    /** Zero without a limit, or null when it is wrong. */
    val limit = if (limitPeriod == null) 0 else parseTimes(maxTimes, MAX_LIMIT)
    val amount = parseAmount(target, wholeOnly = type == HabitType.COUNT)?.takeIf { it > 0 }
    val calendar = LocalAppSettings.current.calendar
    /** Null while something is missing or wrong. */
    val pattern: Pattern? = when (rhythm) {
        Rhythm.WEEKDAYS -> Pattern().takeIf { weekdays.isNotEmpty() }
        Rhythm.INTERVAL -> parseTimes(interval, MAX_INTERVAL)?.let {
            // A new interval begins today; for a new habit, on its start date.
            val anchor = if (habit == null) null else if (before.rhythm == rhythm && before.times == it) before.anchor else today
            Pattern(rhythm, it, anchor = anchor)
        }
        Rhythm.MONTH_DAYS -> Pattern(
            rhythm,
            monthDays = monthDays,
            calendar = if (before.rhythm == rhythm && before.monthDays == monthDays) before.calendar else calendar,
        ).takeIf { monthDays.isNotEmpty() }
        Rhythm.PER_WEEK -> parseTimes(perWeek, 7)?.let { Pattern(rhythm, it) }
        Rhythm.PER_MONTH -> parseTimes(perMonth, MAX_PER_MONTH)?.let { Pattern(rhythm, it) }
    }?.copy(endsOn = endDate)
    val everyDay = DayOfWeek.entries.toSet()
    val planned = pattern?.let { draft.copy(weekdays = if (rhythm == Rhythm.WEEKDAYS) weekdays else everyDay, pattern = it) }
    // A habit to avoid counts every day, and has nothing to reach.
    val result = when (type) {
        HabitType.ONCE -> planned?.copy(target = 1.0, unit = "")
        HabitType.AVOID -> limit?.let {
            draft.copy(
                weekdays = everyDay, pattern = Pattern(endsOn = endDate), target = 1.0, unit = "",
                maxTimes = it, limitPeriod = limitPeriod ?: LimitPeriod.WEEK,
            )
        }
        HabitType.COUNT, HabitType.AMOUNT -> amount?.let { planned?.copy(target = it, unit = unit) }
        HabitType.CHECKLIST ->
            if (namedSteps.isEmpty()) null else planned?.copy(target = namedSteps.size.toDouble(), unit = "", steps = namedSteps)
    }?.let { new -> goalAmount?.let { new.copy(goal = it, goalPeriod = goalPeriod ?: GoalPeriod.MONTH) } }
    val datesFit = endDate.let { it == null || it >= startDate }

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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FormTextField(name, { name = it }, R.string.habit_name, Modifier.fillMaxWidth().focusRequester(nameFocus))
                FormTextField(description, { description = it }, R.string.description_optional, Modifier.fillMaxWidth())
            }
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
                    if (type == HabitType.AMOUNT) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (name in listOf(R.string.unit_minutes, R.string.unit_hours).map { stringResource(it) }) {
                                HabitsChip(name, unit.trim() == name) { unit = name }
                            }
                        }
                        Help(stringResource(R.string.timer_help))
                    }
                }
            }
            if (type == HabitType.CHECKLIST) {
                StepsEditor(steps, nextStepId, onChange = { steps = it })
                if (habit != null && habit.type == HabitType.CHECKLIST) Help(stringResource(R.string.steps_from_today))
            }
            if (type != HabitType.AVOID) {
                RhythmPicker(rhythm, onChange = { rhythm = it })
                when (rhythm) {
                    Rhythm.WEEKDAYS -> WeekdayPicker(weekdays, onChange = { weekdays = it })
                    Rhythm.INTERVAL -> TimesField(
                        interval, { interval = it }, R.string.interval_days, pattern == null,
                        pluralStringResource(R.plurals.number_up_to, MAX_INTERVAL, MAX_INTERVAL), stringResource(R.string.interval_help),
                    )
                    Rhythm.MONTH_DAYS -> MonthDayPicker(monthDays, calendar, onChange = { monthDays = it })
                    Rhythm.PER_WEEK -> TimesField(
                        perWeek, { perWeek = it }, R.string.how_many_times, pattern == null,
                        pluralStringResource(R.plurals.number_up_to, 7, 7), stringResource(R.string.per_week_help),
                    )
                    Rhythm.PER_MONTH -> TimesField(
                        perMonth, { perMonth = it }, R.string.how_many_times, pattern == null,
                        pluralStringResource(R.plurals.number_up_to, MAX_PER_MONTH, MAX_PER_MONTH), stringResource(R.string.per_month_help),
                    )
                }
                if (habit != null && planned != null && !planned.schedule.sameDays(habit.schedule)) {
                    Help(stringResource(R.string.habit_days_from_today))
                }
            }
            DayPartPicker(dayPart, onChange = { dayPart = it })
            if (type != HabitType.AVOID) {
                GoalPicker(goal, { goal = it }, goalPeriod, { goalPeriod = it }, type, unit, isError = goalAmount == null)
            } else {
                LimitPicker(maxTimes, { maxTimes = it }, limitPeriod, { limitPeriod = it }, isError = limit == null)
            }
            StartDatePicker(startDate, today, type, onChange = { startDate = it })
            EndDatePicker(endDate, startDate, today, datesFit, onChange = { endDate = it })
            ReminderPicker(chosenReminders, onChange = { chosenReminders = it })
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                fun setGroup(name: String) {
                    group = name
                    // A known category has its own colour. For a new one, the choice survives correcting the name.
                    if (name.trim() in categories) chosenColor = null
                }
                FormTextField(group, ::setGroup, R.string.category_optional, Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((existing, existingColor) in categories) {
                        HabitColorTheme(existingColor) {
                            HabitsChip(existing.isolated(), existing == group) { setGroup(if (existing == group) "" else existing) }
                        }
                    }
                }
                if (group.isBlank()) Help(stringResource(R.string.category_help))
            }
            if (group.isNotBlank()) ColorPicker(group.trim(), color, onChange = { chosenColor = it })
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = { result?.let { onSave(it, color.takeIf { group.isNotBlank() }, chosenReminders) } },
                    enabled = name.isNotBlank() && result != null && datesFit,
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

private const val MAX_INTERVAL = 365

/** So that it can be reached in February too. */
private const val MAX_PER_MONTH = 28

private fun timesText(before: Pattern, rhythm: Rhythm, default: Int, locale: Locale): String =
    editableAmount((if (before.rhythm == rhythm) before.times else default).toDouble(), locale)

private fun parseTimes(text: String, max: Int): Int? = parseAmount(text, wholeOnly = true)?.toInt()?.takeIf { it in 1..max }

private val Habit.hasTarget get() = type == HabitType.COUNT || type == HabitType.AMOUNT

@Composable
fun Help(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
fun FormTextField(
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

/** What to avoid is the odd one out, so it comes last. */
private val TYPE_ORDER = HabitType.entries.sortedBy { it == HabitType.AVOID }

/** The names of the steps. Empty ones are left out when saving. */
@Composable
private fun StepsEditor(steps: List<Step>, nextStepId: Long, onChange: (List<Step>) -> Unit) {
    /** The one that was just added. */
    var newId by rememberSaveable { mutableStateOf<Long?>(null) }
    fun add() {
        val id = maxOf(nextStepId, steps.maxOfOrNull { it.id + 1 } ?: 0, (newId ?: 0) + 1)
        newId = id
        onChange(steps + Step(id, ""))
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.steps), style = MaterialTheme.typography.titleSmall)
        steps.forEachIndexed { index, step ->
            key(step.id) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { if (step.id == newId) focus.requestFocus() }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = step.name,
                        onValueChange = { name -> onChange(steps.map { if (it.id == step.id) it.copy(name = name) else it }) },
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        label = { Text(stringResource(R.string.step_number, index + 1)) },
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { if (index == steps.lastIndex && step.name.isNotBlank()) add() else defaultKeyboardAction(ImeAction.Next) },
                        ),
                        singleLine = true,
                    )
                    IconButton(
                        onClick = { onChange(steps.toMutableList().apply { add(index - 1, removeAt(index)) }) },
                        enabled = index > 0,
                    ) {
                        Icon(painterResource(R.drawable.ic_up), stringResource(R.string.move_step_up, index + 1))
                    }
                    IconButton(onClick = { onChange(steps - step) }, enabled = steps.size > 1) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_step, index + 1))
                    }
                }
            }
        }
        TextButton(onClick = ::add) { Text(stringResource(R.string.add_step)) }
        Help(stringResource(R.string.steps_help))
    }
}

@Composable
private fun TypePicker(selected: HabitType, locked: Boolean, onChange: (HabitType) -> Unit) {
    Column(Modifier.selectableGroup()) {
        Text(stringResource(R.string.habit_type), style = MaterialTheme.typography.titleSmall)
        if (locked) Help(stringResource(R.string.type_locked))
        for (type in if (locked) listOf(selected) else TYPE_ORDER) {
            val (name, help) = when (type) {
                HabitType.ONCE -> R.string.type_once to R.string.type_once_help
                HabitType.COUNT -> R.string.type_count to R.string.type_count_help
                HabitType.AMOUNT -> R.string.type_amount to R.string.type_amount_help
                HabitType.AVOID -> R.string.type_avoid to R.string.type_avoid_help
                HabitType.CHECKLIST -> R.string.type_checklist to R.string.type_checklist_help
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
private fun ColorPicker(category: String, selected: HabitColor, onChange: (HabitColor) -> Unit) {
    val dark = isSystemInDarkTheme()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.category_color, category), style = MaterialTheme.typography.titleSmall)
        Help(stringResource(R.string.category_color_help))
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
private fun RhythmPicker(selected: Rhythm, onChange: (Rhythm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.how_often), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (rhythm in Rhythm.entries) {
                val name = when (rhythm) {
                    Rhythm.WEEKDAYS -> R.string.rhythm_weekdays
                    Rhythm.INTERVAL -> R.string.rhythm_interval
                    Rhythm.MONTH_DAYS -> R.string.rhythm_month_days
                    Rhythm.PER_WEEK -> R.string.rhythm_per_week
                    Rhythm.PER_MONTH -> R.string.rhythm_per_month
                }
                HabitsChip(stringResource(name), rhythm == selected) { onChange(rhythm) }
            }
        }
    }
}

@get:StringRes
val DayPart.label get() = when (this) {
    DayPart.MORNING -> R.string.part_morning
    DayPart.AFTERNOON -> R.string.part_afternoon
    DayPart.EVENING -> R.string.part_evening
    DayPart.ANY -> R.string.part_any
}

@Composable
private fun DayPartPicker(selected: DayPart, onChange: (DayPart) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.time_of_day), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (part in listOf(DayPart.ANY) + (DayPart.entries - DayPart.ANY)) HabitsChip(stringResource(part.label), part == selected) { onChange(part) }
        }
    }
}

@Composable
private fun TimesField(value: String, onChange: (String) -> Unit, @StringRes label: Int, isError: Boolean, limits: String, help: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FormTextField(value, onChange, label, Modifier.fillMaxWidth(), keyboardType = KeyboardType.Number, isError = isError)
        if (isError) FormError(limits) else Help(help)
    }
}

@Composable
fun FormError(text: String) =
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun MonthDayPicker(selected: Set<Int>, calendar: HabitCalendar, onChange: (Set<Int>) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.month_days, calendarName(calendar)), style = MaterialTheme.typography.titleSmall)
        for (week in (1..31).chunked(7)) {
            Row(Modifier.fillMaxWidth()) {
                for (day in week) {
                    val isSelected = day in selected
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .toggleable(isSelected, role = Role.Checkbox) { onChange(if (isSelected) selected - day else selected + day) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp).background(if (isSelected) colors.primary else Color.Transparent, CircleShape))
                        Text(
                            amountText(day.toDouble()),
                            color = if (isSelected) colors.onPrimary else colors.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (selected.isEmpty()) FormError(stringResource(R.string.habit_days_required)) else Help(stringResource(R.string.month_days_help))
    }
}

/** For a challenge of 30 days, or anything else that is not meant to go on. */
@Composable
private fun EndDatePicker(date: LocalDate?, start: LocalDate, today: LocalDate, fits: Boolean, onChange: (LocalDate?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val afterThirty = maxOf(today, start.plusDays(29))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.end_date), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { open = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(if (date == null) stringResource(R.string.no_end) else rememberFormatter(MEDIUM_DATE).format(date))
            }
            if (date == null) TextButton(onClick = { onChange(afterThirty) }) { Text(stringResource(R.string.for_30_days)) }
            else TextButton(onClick = { onChange(null) }) { Text(stringResource(R.string.remove_end)) }
        }
        if (!fits) FormError(stringResource(R.string.end_before_start)) else if (date != null) Help(stringResource(R.string.end_date_help))
    }
    if (open) {
        // Days that are over keep the schedule they had, so it cannot end in the past.
        DateDialog(
            date = maxOf(today, date ?: afterThirty),
            today = today,
            first = today,
            last = today.plusYears(10),
            onChoose = {
                onChange(it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

@Composable
fun WeekdayPicker(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.habit_days), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            weekFrom(firstDayOfWeek()).forEach { day ->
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
            FormError(stringResource(R.string.habit_days_required))
        }
    }
}

@Composable
private fun StartDatePicker(date: LocalDate, today: LocalDate, type: HabitType, onChange: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.start_date), style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = { open = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text(rememberFormatter(MEDIUM_DATE).format(date))
        }
        Text(
            stringResource(if (type == HabitType.AVOID) R.string.start_date_help_avoid else R.string.start_date_help),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (open) {
        DateDialog(
            date = date,
            today = today,
            first = LocalDate.MIN,
            last = today,
            onChoose = {
                onChange(it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

@Preview
@Composable
private fun HabitFormScreenPreview() {
    HabitsTheme {
        HabitFormScreen(null, LocalDate.of(2026, 12, 23), mapOf("Health" to HabitColor.GREEN), "Health", false, reminders = emptyList(), nextStepId = 1, onSave = { _, _, _ -> }, onCancel = {})
    }
}
