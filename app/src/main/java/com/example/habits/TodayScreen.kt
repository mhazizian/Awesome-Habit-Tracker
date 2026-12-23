package com.example.habits

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/** What the Today screen can do to a habit. */
class HabitActions(
    val open: (habitId: Long) -> Unit,
    val edit: (habitId: Long) -> Unit,
    val setEntry: (habitId: Long, date: LocalDate, entry: DayEntry?) -> Unit,
    val setArchived: (habitId: Long, archived: Boolean) -> Unit,
    val reorder: () -> Unit,
)

/** Shows today, or an earlier day that the user opened to correct it. */
@Composable
fun TodayScreen(
    state: DayState,
    options: HomeOptions,
    listState: LazyListState,
    actions: HabitActions,
    onOptions: (HomeOptions) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenStatistics: () -> Unit,
    onAdd: () -> Unit,
) {
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    fun showUndo(message: String, undo: () -> Unit) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val result = snackbar.showSnackbar(message, resources.getString(R.string.undo), duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun setEntry(habit: HabitRow, entry: DayEntry?) {
        val before = habit.entry
        actions.setEntry(habit.id, state.date, entry)
        val message = when (entry) {
            DayEntry.DONE -> R.string.marked_done
            DayEntry.SKIPPED -> R.string.marked_skipped
            null -> R.string.marked_open
        }
        showUndo(resources.getString(message, habit.name)) { actions.setEntry(habit.id, state.date, before) }
    }

    fun setArchived(habit: HabitRow, archived: Boolean) {
        actions.setArchived(habit.id, archived)
        val message = if (archived) R.string.marked_archived else R.string.marked_restored
        showUndo(resources.getString(message, habit.name)) { actions.setArchived(habit.id, !archived) }
    }

    val scheduled = options.sort(state.scheduled).filter(options::shows)
    val hidden = state.scheduled.size - scheduled.size

    @Composable
    fun LazyItemScope.HabitItem(habit: HabitRow, scheduled: Boolean, archived: Boolean = false) = HabitListRow(
        habit = habit,
        compact = options.compact,
        modifier = Modifier.animateItem(),
        onOpen = { actions.open(habit.id) },
        onCheck = { done: Boolean -> actions.setEntry(habit.id, state.date, if (done) DayEntry.DONE else null) }.takeIf { scheduled },
        onSetEntry = { entry: DayEntry? -> setEntry(habit, entry) }.takeIf { scheduled },
        menu = { close ->
            MenuItem(R.string.edit) { close(); actions.edit(habit.id) }
            MenuItem(if (archived) R.string.restore else R.string.archive) { close(); setArchived(habit, !archived) }
            if (!archived) MenuItem(R.string.reorder) { close(); actions.reorder() }
        },
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Header(
                    state = state,
                    onOpenDay = onOpenDay,
                    onAdd = onAdd,
                    menu = { close ->
                        OptionsMenu(state, options, onOptions, onOpenDay, onOpenStatistics, actions.reorder, close)
                    },
                )
            }
            if (!state.isEmpty && options.showSquares) item { Squares(state, onOpenDay, onOpenStatistics) }
            if (state.isEmpty) {
                item {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.today_empty),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(scheduled, key = { it.id }) { HabitItem(it, scheduled = true) }
            if (hidden > 0) {
                item(key = "hidden") {
                    HorizontalDivider()
                    TextButton(
                        onClick = { onOptions(options.copy(hideFinished = false)) },
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Text(pluralStringResource(R.plurals.show_finished, hidden, hidden))
                    }
                }
            }
            if (state.notScheduled.isNotEmpty() && !options.onlyDue) {
                item {
                    HorizontalDivider()
                    Text(
                        stringResource(
                            if (state.date == state.today) R.string.not_scheduled_today else R.string.not_scheduled_then,
                        ),
                        modifier = Modifier
                            .padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)
                            .semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                // Nothing is finished or unfinished here, so that order does not apply.
                val order = if (options.order == HabitOrder.NAME) options else options.copy(order = HabitOrder.OWN)
                items(order.sort(state.notScheduled), key = { it.id }) { HabitItem(it, scheduled = false) }
            }
            if (state.archived.isNotEmpty()) {
                item {
                    HorizontalDivider()
                    TextButton(
                        onClick = { showArchived = !showArchived },
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                    ) {
                        val label = if (showArchived) R.string.hide_archived else R.string.show_archived
                        Text(stringResource(label, state.archived.size))
                    }
                }
                if (showArchived) {
                    items(state.archived, key = { it.id }) { HabitItem(it, scheduled = false, archived = true) }
                }
            }
        }
    }
}

/** Swiping it opens the day before or after. The menu can do the same. */
@Composable
private fun Header(
    state: DayState,
    onOpenDay: (LocalDate) -> Unit,
    onAdd: () -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
    }
    val isToday = state.date == state.today
    val title = when (state.date) {
        state.today -> stringResource(R.string.today_title)
        state.today.minusDays(1) -> stringResource(R.string.yesterday_title)
        else -> state.date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    }
    val progress = when {
        state.scheduled.isEmpty() -> stringResource(R.string.today_nothing_scheduled)
        state.dueCount == 0 -> stringResource(R.string.today_all_skipped)
        state.doneCount == state.dueCount -> stringResource(R.string.today_all_done)
        else -> stringResource(R.string.today_progress, state.doneCount, state.dueCount)
    }
    val date = formatter.format(state.date)
    var menuOpen by remember { mutableStateOf(false) }

    SwipeBox(
        onSwipeToEnd = { onOpenDay(state.date.minusDays(1)) }.takeIf { !state.isEmpty },
        onSwipeToStart = { onOpenDay(state.date.plusDays(1)) }.takeIf { !isToday },
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = if (isToday) 18.dp else 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        if (state.isEmpty) date else stringResource(R.string.today_subtitle, date, progress),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (!state.isEmpty) {
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(52.dp)) {
                            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.options))
                        }
                        HabitsMenu(menuOpen, onClose = { menuOpen = false }) { menu { menuOpen = false } }
                    }
                }
                FilledIconButton(
                    onClick = onAdd,
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.add_habit))
                }
            }
            if (!isToday) {
                TextButton(
                    onClick = { onOpenDay(state.today) },
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                ) {
                    Text(stringResource(R.string.back_to_today))
                }
            }
        }
    }
}

@Composable
private fun OptionsMenu(
    state: DayState,
    options: HomeOptions,
    onOptions: (HomeOptions) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenStatistics: () -> Unit,
    onReorder: () -> Unit,
    close: () -> Unit,
) {
    MenuItem(R.string.previous_day) { close(); onOpenDay(state.date.minusDays(1)) }
    if (state.date != state.today) MenuItem(R.string.next_day) { close(); onOpenDay(state.date.plusDays(1)) }
    MenuItem(R.string.statistics) { close(); onOpenStatistics() }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    MenuHeading(R.string.sort_by)
    for (order in HabitOrder.entries) {
        val label = when (order) {
            HabitOrder.OWN -> R.string.order_own
            HabitOrder.NAME -> R.string.order_name
            HabitOrder.UNFINISHED_FIRST -> R.string.order_unfinished
        }
        MenuItem(label, checked = order == options.order) { close(); onOptions(options.copy(order = order)) }
    }
    MenuItem(R.string.reorder) { close(); onReorder() }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    MenuHeading(R.string.show)
    // These stay open, because several are often changed together.
    MenuItem(R.string.hide_finished, options.hideFinished) { onOptions(options.copy(hideFinished = !options.hideFinished)) }
    MenuItem(R.string.only_due, options.onlyDue) { onOptions(options.copy(onlyDue = !options.onlyDue)) }
    MenuItem(R.string.compact_rows, options.compact) { onOptions(options.copy(compact = !options.compact)) }
    MenuItem(R.string.show_squares, options.showSquares) { onOptions(options.copy(showSquares = !options.showSquares)) }
}

/** Outlined, because it has the same colour as the screen behind it. */
@Composable
private fun HabitsMenu(open: Boolean, onClose: () -> Unit, offset: DpOffset = DpOffset.Zero, items: @Composable () -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onClose,
        offset = offset,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        items()
    }
}

@Composable
private fun MenuHeading(@StringRes text: Int) {
    Text(
        stringResource(text),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** With [checked] the item is an option that is on or off. */
@Composable
private fun MenuItem(@StringRes text: Int, checked: Boolean? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(text)) },
        onClick = onClick,
        modifier = if (checked == null) Modifier else Modifier.semantics { selected = checked },
        trailingIcon = if (checked != true) null else {
            { Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary) }
        },
    )
}

/** The heading opens statistics, a square opens its day. */
@Composable
private fun Squares(state: DayState, onOpenDay: (LocalDate) -> Unit, onOpenStatistics: () -> Unit) {
    val days = state.squares
    val summary = stringResource(R.string.last_7_days_summary, days.sumOf { it.share.done }, days.sumOf { it.share.due })
    val openLabel = stringResource(R.string.open_statistics)
    val locale = LocalConfiguration.current.locales[0]
    val title = if (days.last().date == state.today) {
        stringResource(R.string.last_7_days)
    } else {
        val formatter = remember(locale) {
            DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
        }
        stringResource(R.string.date_range, formatter.format(days.first().date), formatter.format(days.last().date))
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        Row(
            Modifier
                .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenStatistics)
                .semantics { if (days.last().date == state.today) contentDescription = summary }
                .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
            )
            Icon(
                painterResource(R.drawable.ic_next),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WeekSquares(days, Modifier.padding(horizontal = 24.dp), selected = state.date, onSelect = onOpenDay)
    }
}

/**
 * A long press opens a menu with everything that swiping does, and [menu] below it.
 * Habits that are not scheduled have no [onCheck] and [onSetEntry], and cannot be swiped.
 */
@Composable
private fun HabitListRow(
    habit: HabitRow,
    compact: Boolean,
    onOpen: () -> Unit,
    onCheck: ((Boolean) -> Unit)?,
    onSetEntry: ((DayEntry?) -> Unit)?,
    modifier: Modifier = Modifier,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val toggleDone = onSetEntry?.let { { it(if (habit.done) null else DayEntry.DONE) } }
    val toggleSkipped = onSetEntry?.let { { it(if (habit.entry == DayEntry.SKIPPED) null else DayEntry.SKIPPED) } }
    val doneLabel = if (habit.done) R.string.mark_open else R.string.mark_done
    val skipLabel = if (habit.entry == DayEntry.SKIPPED) R.string.unskip else R.string.skip

    Column(modifier) {
        HorizontalDivider()
        SwipeBox(
            onSwipeToEnd = toggleDone,
            onSwipeToStart = toggleSkipped,
            behind = { toEnd -> SwipeHint(toEnd, stringResource(if (toEnd) doneLabel else skipLabel)) },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val vertical = if (compact) 4.dp else 12.dp
                Column(
                    Modifier
                        .weight(1f)
                        .combinedClickable(
                            onClickLabel = stringResource(R.string.open_details),
                            onLongClickLabel = stringResource(R.string.more_actions),
                            onLongClick = { menuOpen = true },
                            onClick = onOpen,
                        )
                        .heightIn(min = 48.dp)
                        .padding(start = 24.dp, end = 12.dp, top = vertical, bottom = vertical),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Text(habit.name, style = MaterialTheme.typography.bodyLarge)
                    if (!compact) DotsAndStreak(habit)
                }
                if (onCheck != null) CheckButton(habit, compact, onCheck)
            }
            HabitsMenu(menuOpen, onClose = { menuOpen = false }, offset = DpOffset(24.dp, 0.dp)) {
                if (toggleDone != null) MenuItem(doneLabel) { menuOpen = false; toggleDone() }
                if (toggleSkipped != null) MenuItem(skipLabel) { menuOpen = false; toggleSkipped() }
                menu { menuOpen = false }
            }
        }
    }
}

/** Says what letting go will do. */
@Composable
private fun SwipeHint(toEnd: Boolean, label: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxSize()
            .background(if (toEnd) colors.primaryContainer else colors.outlineVariant)
            .padding(horizontal = 16.dp)
            .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp, if (toEnd) Alignment.Start else Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (toEnd) colors.onPrimaryContainer else colors.onSurface
        Icon(
            painterResource(if (toEnd) R.drawable.ic_check else R.drawable.ic_skip),
            contentDescription = null,
            tint = color,
        )
        Text(label, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun DotsAndStreak(habit: HabitRow) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        WeekDots(habit.week)
        Text(
            if (habit.streak == 0) {
                stringResource(R.string.streak_none)
            } else {
                pluralStringResource(R.plurals.streak_days, habit.streak, habit.streak)
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun WeekDots(week: List<DayMark>) {
    // Today is left out of the summary: the check button already announces it.
    val past = week.dropLast(1)
    val summary = stringResource(
        R.string.week_summary,
        past.count { it == DayMark.DONE },
        past.count { it == DayMark.OPEN },
    )
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        past.forEach { Dot(it) }
        Box(
            Modifier
                .size(17.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Dot(week.last())
        }
    }
}

@Composable
private fun Dot(mark: DayMark) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.size(10.dp), contentAlignment = Alignment.Center) {
        when (mark) {
            DayMark.DONE -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary, CircleShape))
            DayMark.OPEN -> Box(Modifier.fillMaxSize().border(1.5.dp, muted, CircleShape))
            DayMark.SKIPPED -> Box(Modifier.size(5.dp).background(muted, CircleShape))
            DayMark.NOT_SCHEDULED -> Box(Modifier.size(10.dp, 2.dp).background(muted.copy(alpha = 0.55f), CircleShape))
        }
    }
}

@Composable
private fun CheckButton(habit: HabitRow, compact: Boolean, onCheck: (Boolean) -> Unit) {
    val done = habit.done
    val skipped = habit.entry == DayEntry.SKIPPED
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (done) colors.primary else colors.primary.copy(alpha = 0f), label = "fill")
    val outline by animateColorAsState(if (done) colors.primary else if (skipped) colors.outlineVariant else colors.outline, label = "outline")
    val state = stringResource(
        if (done) R.string.state_done else if (skipped) R.string.state_skipped else R.string.state_not_done,
    )
    Box(
        modifier = Modifier
            .size(if (compact) 48.dp else 52.dp)
            .clip(CircleShape)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = onCheck)
            .padding(if (compact) 5.dp else 0.dp)
            .background(fill, CircleShape)
            .border(2.dp, outline, CircleShape)
            .semantics {
                contentDescription = habit.name
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        if (done || skipped) {
            Icon(
                painterResource(if (done) R.drawable.ic_check else R.drawable.ic_skip),
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = if (done) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun TodayScreenPreview() {
    val done = DayMark.DONE
    val open = DayMark.OPEN
    val off = DayMark.NOT_SCHEDULED
    HabitsTheme {
        TodayScreen(
            state = DayState(
                date = LocalDate.of(2026, 12, 23),
                today = LocalDate.of(2026, 12, 23),
                scheduled = listOf(
                    HabitRow(1, "Read 20 minutes", listOf(done, done, open, done, done, done, open), 3),
                    HabitRow(4, "Stretch", listOf(done, done, done, open, done, done, DayMark.SKIPPED), 2),
                    HabitRow(2, "Write 200 words", listOf(done, done, off, off, done, done, done), 8),
                ),
                notScheduled = listOf(HabitRow(3, "Long run", listOf(off, off, open, off, off, off, off), 0)),
                archived = emptyList(),
                squares = listOf(0, 1, 2, 3, 4, 2, 1).mapIndexed { i, n ->
                    DatedShare(LocalDate.of(2026, 12, 17 + i), Share(n, 4))
                },
            ),
            listState = rememberLazyListState(),
            options = HomeOptions(),
            actions = HabitActions({}, {}, { _, _, _ -> }, { _, _ -> }, {}),
            onOptions = {},
            onOpenDay = {},
            onOpenStatistics = {},
            onAdd = {},
        )
    }
}
