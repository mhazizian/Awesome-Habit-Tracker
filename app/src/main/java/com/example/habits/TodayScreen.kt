package com.example.habits

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.abs
import kotlinx.coroutines.launch

/** What the Today screen can do to a habit. */
class HabitActions(
    val open: (habitId: Long) -> Unit,
    val edit: (habitId: Long) -> Unit,
    val setEntry: (habitId: Long, date: LocalDate, entry: DayEntry?) -> Unit,
    val addOne: (habitId: Long, date: LocalDate, target: Double) -> Unit,
    val setArchived: (habitId: Long, archived: Boolean) -> Unit,
    val reorder: () -> Unit,
    /** Puts these habits into this order, and leaves all others where they are. */
    val move: (habitIds: List<Long>) -> Unit,
    val toggleStep: (habitId: Long, date: LocalDate, step: Long, all: Set<Long>) -> Unit,
    val setNote: (habitId: Long, date: LocalDate, text: String) -> Unit,
    /** For the habit and day, or null to return to the running one. */
    val openTimer: (habitId: Long?, date: LocalDate) -> Unit,
    val endPause: (Pause) -> Unit,
)

/** Shows today, or an earlier day that the user opened to correct it. */
@Composable
fun TodayScreen(
    state: DayState,
    options: HomeOptions,
    listState: LazyListState,
    categories: Map<String, HabitColor>,
    actions: HabitActions,
    onOptions: (HomeOptions) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenMosaic: () -> Unit,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    timer: HabitTimer? = null,
    newVersion: String? = null,
    onDismissVersion: (String) -> Unit = {},
    backup: BackupState = BackupState(),
    copyActions: CopyActions? = null,
) {
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showFinished by rememberSaveable { mutableStateOf(false) }
    var showNotScheduled by rememberSaveable { mutableStateOf(false) }
    /** The habit whose amount is being entered, or whose checklist is open. */
    var enteringId by rememberSaveable { mutableStateOf<Long?>(null) }
    var notingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    fun showUndo(message: String, onNote: (() -> Unit)? = null, undo: () -> Unit) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val result = snackbar.showSnackbar(UndoVisuals(message, resources.getString(R.string.undo), onNote))
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    val message = backup.message
    LaunchedEffect(message) {
        if (message == null || copyActions == null) return@LaunchedEffect
        snackbar.showSnackbar(resources.getString(message))
        copyActions.messageShown()
    }

    val ticks = remember { Ticks(scope) }
    fun undoEntry(habit: HabitRow, before: DayEntry?) {
        ticks.forget(habit.id)
        actions.setEntry(habit.id, state.date, before)
    }

    fun setEntry(habit: HabitRow, entry: DayEntry?) {
        ticks.expect(habit)
        val before = habit.entry
        actions.setEntry(habit.id, state.date, entry)
        val message = when (entry) {
            is DayEntry.Amount -> R.string.marked_done
            DayEntry.Skipped -> R.string.marked_skipped
            null -> R.string.marked_open
        }
        showUndo(resources.getString(message, habit.name.isolated())) { undoEntry(habit, before) }
    }

    fun addOccurrence(habit: HabitRow) {
        val before = habit.entry
        ticks.expect(habit)
        actions.addOne(habit.id, state.date, habit.target)
        val note = {
            // The message can still be there on another day.
            onOpenDay(state.date)
            notingId = habit.id
        }
        showUndo(resources.getString(R.string.occurred_once, habit.name.isolated()), note) { undoEntry(habit, before) }
    }

    fun setArchived(habit: HabitRow, archived: Boolean) {
        actions.setArchived(habit.id, archived)
        val message = if (archived) R.string.marked_archived else R.string.marked_restored
        showUndo(resources.getString(message, habit.name.isolated())) { actions.setArchived(habit.id, !archived) }
    }

    val drag = rememberDragToReorder(listState)
    // By then the order that was dragged is the one of the list.
    LaunchedEffect(state, options) { drag.forget() }
    val groups = options.groups(state.scheduled, ticks::isFinished)
        .map { (part, rows) -> part to drag.arrange(rows.filter { options.shows(it, ticks::isFinished) }) { it.id } }.filter { it.second.isNotEmpty() }
    val scheduled = groups.flatMap { it.second }
    val hidden = state.scheduled.size - scheduled.size

    // The list would otherwise follow the row at its top, also when that one was just finished and goes to the bottom.
    val shownIds = scheduled.map { it.id }
    val lastIds = remember { arrayOf(shownIds) }
    SideEffect {
        if (drag.draggedId == null && shownIds != lastIds[0] && shownIds.toSet() == lastIds[0].toSet()) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        lastIds[0] = shownIds
    }

    val chart = rememberWeekChartState(state.date, state.today)
    val allDone = state.dueCount > 0 && state.doneCount == state.dueCount
    val wasAllDone = remember(state.date) { booleanArrayOf(allDone) }
    var bounces by remember { mutableIntStateOf(0) }
    LaunchedEffect(allDone, state.date) {
        if (allDone && !wasAllDone[0] && ticks.isAnyExpected) bounces++
        wasAllDone[0] = allDone
    }

    @Composable
    fun LazyItemScope.HabitItem(habit: HabitRow, scheduled: Boolean, archived: Boolean = false, among: List<HabitRow> = emptyList()) = HabitListRow(
        habit = habit,
        motion = rememberRowMotion(habit, state.date, ticks),
        compact = options.compact,
        modifier = Modifier.movedBy(drag, habit.id, this),
        drag = drag,
        among = among.map { it.id },
        onMove = actions.move,
        onOpen = { actions.open(habit.id) },
        entry = EntryActions(
            setQuietly = { ticks.expect(habit); actions.setEntry(habit.id, state.date, it) },
            set = { setEntry(habit, it) },
            addQuietly = { ticks.expect(habit); actions.addOne(habit.id, state.date, habit.target) },
            add = { addOccurrence(habit) },
            enter = { enteringId = habit.id },
        ).takeIf { scheduled },
        menu = { close ->
            if (scheduled && habit.timeUnit != null) MenuItem(R.string.timer) { close(); actions.openTimer(habit.id, state.date) }
            if (!archived) MenuItem(R.string.note) { close(); notingId = habit.id }
            MenuItem(R.string.edit) { close(); actions.edit(habit.id) }
            MenuItem(if (archived) R.string.restore else R.string.archive) { close(); setArchived(habit, !archived) }
            if (!archived) MenuItem(R.string.reorder) { close(); actions.reorder() }
        },
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) { UndoSnackbar(it) } },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Header(
                    state = state,
                    star = if (state.isEmpty || !options.showMosaic) null else ({ HeaderStar(state, bounces, onOpenMosaic) }),
                    onOpenDay = onOpenDay,
                    onAdd = onAdd,
                    menu = { close ->
                        if (!state.isEmpty) {
                            MenuItem(R.string.statistics) { close(); onOpenStatistics() }
                            MenuItem(R.string.sort_and_show) { close(); optionsOpen = true }
                        }
                        MenuItem(R.string.settings) { close(); onOpenSettings() }
                    },
                )
            }
            if (timer != null) item(key = "timer") { TimerBanner(timer, onOpen = { actions.openTimer(null, state.date) }) }
            state.pause?.let { pause ->
                item(key = "pause") { PauseBanner(pause, onEnd = { actions.endPause(pause) }.takeIf { state.date == state.today }) }
            }
            if (newVersion != null) item(key = "update") { UpdateBanner(newVersion, onDismiss = { onDismissVersion(newVersion) }) }
            // One line of news is enough.
            else if (copyActions != null && !state.isEmpty && state.date == state.today && backup.needsReminder(state.today)) {
                item(key = "copy") { CopyBanner(backup, copyActions) }
            }
            if (!state.isEmpty && options.showSquares) item { Week(state, chart, bounces, onOpenDay, onOpenStatistics) }
            if (categories.isNotEmpty()) {
                item { CategoryFilter(categories, options.category) { onOptions(options.copy(category = it)) } }
            }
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
            groups.forEachIndexed { index, (part, rows) ->
                // Either all of a group are, or none.
                val finished = options.finishedLast && ticks.isFinished(rows.first())
                if (finished) item(key = "finished") {
                    FoldHeading(stringResource(R.string.finished), rows.size, showFinished, apart = index > 0, Modifier.animateItem()) { showFinished = it }
                }
                if (part != null) item(key = part.name) { PartHeading(part, Modifier.animateItem()) }
                if (!finished || showFinished) items(rows, key = { it.id }) { HabitItem(it, scheduled = true, among = rows) }
            }
            if (hidden > 0) {
                item(key = "hidden") {
                    HorizontalDivider()
                    TextButton(
                        onClick = { showFinished = true; onOptions(options.copy(hideFinished = false)) },
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Text(pluralStringResource(R.plurals.show_finished, hidden, hidden))
                    }
                }
            }
            if (state.notScheduled.isNotEmpty() && !options.onlyDue) {
                item(key = "not scheduled") {
                    val label = stringResource(if (state.date == state.today) R.string.not_scheduled_today else R.string.not_scheduled_then)
                    // Finished habits in between are already apart from what is left to do.
                    val apart = scheduled.isNotEmpty() && (!options.finishedLast || !ticks.isFinished(scheduled.last()))
                    FoldHeading(label, state.notScheduled.size, showNotScheduled, apart, Modifier.animateItem()) { showNotScheduled = it }
                }
                // Nothing is finished or unfinished here.
                val order = options.copy(finishedLast = false, byTime = false)
                val rows = drag.arrange(order.sort(state.notScheduled)) { it.id }
                if (showNotScheduled) items(rows, key = { it.id }) { HabitItem(it, scheduled = false, among = rows) }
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

    if (optionsOpen) {
        OptionsSheet(
            options,
            onOptions,
            onReorder = { optionsOpen = false; actions.reorder() },
            onClose = { optionsOpen = false },
        )
    }

    val noting = (state.scheduled + state.notScheduled).find { it.id == notingId }
    if (noting != null) {
        NoteDialog(
            title = noting.name,
            note = noting.note,
            onSave = {
                actions.setNote(noting.id, state.date, it)
                notingId = null
            },
            onDismiss = { notingId = null },
        )
    }

    val entering = state.scheduled.find { it.id == enteringId }
    if (entering?.type == HabitType.CHECKLIST) {
        ChecklistDialog(
            title = entering.name,
            steps = entering.steps,
            checked = entering.checkedSteps,
            onToggle = { ticks.expect(entering); actions.toggleStep(entering.id, state.date, it, entering.stepIds) },
            onDismiss = { enteringId = null },
        )
    } else if (entering != null) {
        AmountDialog(
            title = entering.name,
            type = entering.type,
            unit = entering.unit,
            amount = entering.amount,
            onSave = {
                ticks.expect(entering)
                actions.setEntry(entering.id, state.date, DayEntry.Amount(it, entering.target))
                enteringId = null
            },
            onDismiss = { enteringId = null },
            onTimer = { enteringId = null; actions.openTimer(entering.id, state.date) }.takeIf { entering.timeUnit != null },
        )
    }
}

/** What can be recorded for a habit on the day on screen. The quiet ones show no "Undo". */
private class EntryActions(
    val setQuietly: (DayEntry?) -> Unit,
    val set: (DayEntry?) -> Unit,
    val addQuietly: () -> Unit,
    val add: () -> Unit,
    val enter: () -> Unit,
)

@Composable
fun CategoryFilter(categories: Map<String, HabitColor>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).selectableGroup(),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(listOf<String?>(null) + categories.keys) { category ->
            // A category that no longer exists shows everything.
            val isSelected = category == selected?.takeIf { it in categories }
            HabitColorTheme(categories[category] ?: HabitColor.SAFFRON) {
                HabitsChip(category?.isolated() ?: stringResource(R.string.all_categories), isSelected) { onSelect(category) }
            }
        }
    }
}

/** Swiping it opens the day before or after. Screen readers have actions for that on the title. */
@Composable
private fun Header(
    state: DayState,
    star: (@Composable () -> Unit)?,
    onOpenDay: (LocalDate) -> Unit,
    onAdd: () -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = rememberFormatter("EEEdMMM")
    val isToday = state.date == state.today
    val title = when (state.date) {
        state.today -> stringResource(R.string.today_title)
        state.today.minusDays(1) -> stringResource(R.string.yesterday_title)
        else -> state.date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    }
    val progress = when {
        state.dueCount == 0 && state.pause != null -> stringResource(R.string.today_paused)
        state.dueCount == 0 && state.skippedCount == 0 -> stringResource(R.string.today_nothing_scheduled)
        state.dueCount == 0 -> stringResource(R.string.today_all_skipped)
        state.doneCount == state.dueCount -> stringResource(R.string.today_all_done)
        else -> stringResource(R.string.today_progress, state.doneCount, state.dueCount)
    }
    val date = formatter.format(state.date)
    val previous = stringResource(R.string.previous_day)
    val next = stringResource(R.string.next_day)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            modifier = Modifier.weight(1f, fill = false).semantics {
                                heading()
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction(previous) { onOpenDay(state.date.minusDays(1)); true }.takeIf { !state.isEmpty },
                                    CustomAccessibilityAction(next) { onOpenDay(state.date.plusDays(1)); true }.takeIf { !isToday },
                                )
                            },
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        star?.invoke()
                    }
                    Text(
                        if (state.isEmpty) date else stringResource(R.string.today_subtitle, date, progress),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(52.dp)) {
                        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.options))
                    }
                    HabitsMenu(menuOpen, onClose = { menuOpen = false }) { menu { menuOpen = false } }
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

/** Outlined, because it has the same colour as the screen behind it. */
@Composable
fun HabitsMenu(open: Boolean, onClose: () -> Unit, offset: DpOffset = DpOffset.Zero, items: @Composable () -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onClose,
        offset = offset,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        items()
    }
}

/** With [checked] the item is an option that is on or off. */
@Composable
fun MenuItem(@StringRes text: Int, checked: Boolean? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(text)) },
        onClick = onClick,
        modifier = if (checked == null) Modifier else Modifier.semantics { selected = checked },
        trailingIcon = if (checked != true) null else {
            { Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary) }
        },
    )
}

/** The heading is about the days in view and opens statistics. A column opens its day. */
@Composable
private fun Week(state: DayState, chart: WeekChartState, bounces: Int, onOpenDay: (LocalDate) -> Unit, onOpenStatistics: () -> Unit) {
    val days = state.shares.week(state.today.minusDays(chart.newest.toLong()))
    val total = stringResource(R.string.done_of, days.sumOf { it.share.done }, days.sumOf { it.share.due })
    val openLabel = stringResource(R.string.open_statistics)
    val title = if (days.last().date == state.today) {
        stringResource(R.string.last_7_days)
    } else {
        val calendar = LocalAppSettings.current.calendar
        val last = days.last().date
        val withYear = calendar.yearStart(last) != calendar.yearStart(state.today)
        stringResource(R.string.date_range, rememberFormatter("dMMM").format(days.first().date), rememberFormatter(if (withYear) MEDIUM_DATE else "dMMM").format(last))
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        Row(
            Modifier
                .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenStatistics)
                .semantics(mergeDescendants = true) {}
                .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(total, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Icon(
                painterResource(R.drawable.ic_next),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WeekChart(chart, state.shares, state.today, selected = state.date, onSelect = onOpenDay, bounces = bounces)
    }
}

/**
 * Holding a row and letting go opens a menu with everything that swiping does, and [menu] below it. Holding and dragging it moves it
 * [among] others.
 * Habits that are not scheduled have no [entry], and cannot be swiped.
 */
@Composable
private fun HabitListRow(
    habit: HabitRow,
    motion: RowMotion,
    compact: Boolean,
    drag: DragToReorder,
    among: List<Long>,
    onMove: (habitIds: List<Long>) -> Unit,
    onOpen: () -> Unit,
    entry: EntryActions?,
    modifier: Modifier = Modifier,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val avoid = habit.type == HabitType.AVOID
    val happened = habit.mark == DayMark.OCCURRED
    val full = habit.full
    val toEnd: (() -> Unit)? = entry?.let { if (avoid) it.add else ({ it.set(if (habit.done) null else full) }) }
    val toStart: (() -> Unit)? = entry?.takeIf { habit.canSkip }?.let { { it.set(if (habit.skipped) null else DayEntry.Skipped) } }
    val endLabel = if (avoid) R.string.add_occurrence else if (habit.done) R.string.mark_open else R.string.mark_done
    val startLabel = if (habit.skipped) R.string.unskip else R.string.skip

    HabitColorTheme(if (avoid) habit.color.besideRed() else habit.color) { Column(modifier) {
        HorizontalDivider()
        SwipeBox(
            onSwipeToEnd = toEnd,
            onSwipeToStart = toStart,
            actAfter = true,
            behind = { end -> SwipeHint(end, stringResource(if (end) endLabel else startLabel), avoid) },
        ) {
            val colors = MaterialTheme.colorScheme
            val background by animateColorAsState(if (happened) colors.errorContainer else colors.background, label = "background")
            val bar by animateDpAsState(if (happened) 6.dp else 0.dp, label = "bar")
            val tint by animateFloatAsState(if (habit.done) 1f else 0f, tween(350), label = "tint")
            // Like the ring of the button, the tint reaches as far as the target was reached.
            val part by animateFloatAsState(
                if (avoid || habit.skipped || habit.type == HabitType.ONCE) 0f else (habit.amount / habit.target).coerceIn(0.0, 1.0).toFloat(),
                label = "part",
            )
            ReactionColors(motion.isFlashing, motion.isWashing) { Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = motion.offset.dp.toPx() }
                    .background(background)
                    .drawBehind {
                        val rtl = layoutDirection == LayoutDirection.Rtl
                        if (part > 0) {
                            val reached = size.width * part
                            drawRect(colors.primary.copy(alpha = TINT * (1 - tint)), Offset(if (rtl) size.width - reached else 0f, 0f), Size(reached, size.height))
                        }
                        if (tint > 0) drawRect(colors.primary.copy(alpha = TINT * tint))
                        with(motion) { drawReaction(colors.primary, colors.error, BUTTON_MIDDLE) }
                        val width = bar.toPx()
                        drawRect(colors.error, Offset(if (rtl) size.width - width else 0f, 0f), Size(width, size.height))
                    }
                    .padding(end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Not those of the row itself, while it is red.
                val text = MaterialTheme.colorScheme
                val vertical = if (compact) 4.dp else 12.dp
                val moreActions = stringResource(R.string.more_actions)
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(onClickLabel = stringResource(R.string.open_details), onClick = onOpen)
                        .semantics { onLongClick(moreActions) { menuOpen = true; true } }
                        .holdOrDrag(habit.id, drag, among, onMove, onHold = { menuOpen = true })
                        .heightIn(min = 48.dp)
                        .padding(start = 24.dp, end = 12.dp, top = vertical, bottom = vertical),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (avoid) {
                            Icon(painterResource(R.drawable.ic_avoid), stringResource(R.string.to_avoid), Modifier.size(18.dp), tint = text.error)
                        }
                        Text(
                            habit.name.isolated(),
                            color = if (happened) text.onErrorContainer else text.onBackground,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (!compact && habit.description.isNotEmpty()) {
                        Text(
                            habit.description.isolated(),
                            color = if (happened) text.onErrorContainer else text.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!compact) DotsAndStreak(habit)
                    if (!compact && habit.note.isNotEmpty()) {
                        Text(
                            habit.note.isolated(),
                            color = if (happened) text.onErrorContainer else text.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val button = Modifier.graphicsLayer {
                    scaleX = motion.scale
                    scaleY = motion.scale
                }
                when {
                    entry == null -> Unit
                    habit.type == HabitType.ONCE -> CheckButton(habit, compact, button) { entry.setQuietly(if (it) full else null) }
                    // Not quietly: the whole row turns red, so a slip of the finger needs an "Undo".
                    avoid -> AvoidButton(habit, compact, button, onTap = entry.add, onEnter = entry.enter)
                    else -> CounterButton(
                        habit,
                        compact,
                        button,
                        // Adding one makes little sense for minutes or pages, so amounts are typed. Steps have names.
                        onTap = if (habit.type == HabitType.AMOUNT || habit.type == HabitType.CHECKLIST) entry.enter else entry.addQuietly,
                        onEnter = entry.enter,
                    )
                }
            } }
            HabitsMenu(menuOpen, onClose = { menuOpen = false }, offset = DpOffset(24.dp, 0.dp)) {
                if (toEnd != null) MenuItem(endLabel) { menuOpen = false; toEnd() }
                if (toStart != null) MenuItem(startLabel) { menuOpen = false; toStart() }
                if (entry != null && habit.type != HabitType.ONCE) {
                    MenuItem(if (habit.type == HabitType.CHECKLIST) R.string.open_checklist else R.string.enter_number) { menuOpen = false; entry.enter() }
                }
                menu { menuOpen = false }
            }
        }
    } }
}

/** Holding a row lifts it. [onHold] is for letting go of it without having moved it. */
@Composable
private fun Modifier.holdOrDrag(
    habitId: Long,
    drag: DragToReorder,
    among: List<Long>,
    onMove: (habitIds: List<Long>) -> Unit,
    onHold: () -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentAmong by rememberUpdatedState(among)
    val currentOnMove by rememberUpdatedState(onMove)
    return pointerInput(habitId, drag) {
        var moved = false
        var distance = 0f
        detectDragGesturesAfterLongPress(
            onDragStart = {
                moved = false
                distance = 0f
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                drag.start(habitId, currentAmong)
            },
            onDragEnd = {
                drag.end()?.let(currentOnMove)
                if (!moved) onHold()
            },
            onDragCancel = { drag.end()?.let(currentOnMove) },
        ) { change, delta ->
            change.consume()
            distance += delta.y
            // A finger never holds quite still.
            if (abs(distance) > viewConfiguration.touchSlop) moved = true
            if (moved) drag.drag(delta.y)
        }
    }
}

/**
 * Shows or hides the [count] habits below it, with which there is nothing to do.
 *
 * @param apart from habits above it that are left to do, with space and a stronger line than between habits
 */
@Composable
private fun FoldHeading(label: String, count: Int, open: Boolean, apart: Boolean, modifier: Modifier, onOpen: (Boolean) -> Unit) = Column(modifier) {
    if (apart) HorizontalDivider(Modifier.padding(top = 40.dp), thickness = 4.dp, color = MaterialTheme.colorScheme.outline) else HorizontalDivider()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onOpen(!open) }
            .semantics {
                heading()
                if (open) collapse { onOpen(false); true } else expand { onOpen(true); true }
            }
            .padding(start = 24.dp, end = 30.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.with_count, label, amountText(count.toDouble())), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        val turn by animateFloatAsState(if (open) 180f else 0f, label = "turn")
        Icon(painterResource(R.drawable.ic_expand), null, Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PartHeading(part: DayPart, modifier: Modifier) = Column(modifier) {
    HorizontalDivider()
    Text(
        stringResource(part.label),
        Modifier.padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** @param onNote null when there is nothing to write about */
private class UndoVisuals(override val message: String, override val actionLabel: String, val onNote: (() -> Unit)?) : SnackbarVisuals {
    override val withDismissAction = false

    /** Longer with two things to choose from. */
    override val duration = if (onNote == null) SnackbarDuration.Short else SnackbarDuration.Long
}

@Composable
private fun UndoSnackbar(data: SnackbarData) {
    val visuals = data.visuals
    val onNote = (visuals as? UndoVisuals)?.onNote ?: return Snackbar(data)
    val colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)
    Snackbar(
        modifier = Modifier.padding(12.dp),
        action = {
            FlowRow {
                TextButton(onClick = { data.dismiss(); onNote() }, colors = colors) { Text(stringResource(R.string.add_short_note)) }
                TextButton(onClick = data::performAction, colors = colors) { Text(visuals.actionLabel.orEmpty()) }
            }
        },
        actionOnNewLine = true,
    ) { Text(visuals.message) }
}

/** From the end of a row to the middle of its button, in dp. */
private const val BUTTON_MIDDLE = 42f

/** So that everything on a row stays readable while it is red, or full of colour, for a moment. */
@Composable
private fun ReactionColors(flashing: Boolean, washing: Boolean, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val on = base.onError
    val colors = if (!flashing) base.copy(onSurfaceVariant = if (washing) base.onSurface else base.onSurfaceVariant) else base.copy(
        primary = on, onPrimary = base.error, error = on, onError = base.error, onErrorContainer = on, onBackground = on, onSurface = on, onSurfaceVariant = on, outline = on,
    )
    MaterialTheme(colors, content = content)
}

/** Says what letting go will do. */
@Composable
private fun SwipeHint(toEnd: Boolean, label: String, avoid: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxSize()
            .background(if (toEnd && avoid) colors.error else if (toEnd) colors.primaryContainer else colors.outlineVariant)
            .padding(horizontal = 16.dp)
            .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp, if (toEnd) Alignment.Start else Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (toEnd && avoid) colors.onError else if (toEnd) colors.onPrimaryContainer else colors.onSurface
        Icon(
            painterResource(if (toEnd && avoid) R.drawable.ic_close else if (toEnd) R.drawable.ic_check else R.drawable.ic_skip),
            contentDescription = null,
            tint = color,
        )
        Text(label, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** What was reached today stands beside the dots. The goals and the streak are smaller and grey. */
@Composable
private fun DotsAndStreak(habit: HabitRow) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        WeekDots(habit)
        if (habit.type == HabitType.AVOID) {
            AvoidStatus(habit)
            return@FlowRow
        }
        if (habit.type != HabitType.ONCE) {
            Text(
                progressText(habit.type, habit.amount, habit.target, habit.unit),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        habit.goal?.let {
            val text = if (it.unit == StreakUnit.MONTHS) R.string.goal_month else R.string.goal_week
            Detail(stringResource(text, it.done, it.target))
        }
        habit.progress?.let { Detail(goalText(it, habit.type, habit.unit)) }
        Detail(
            if (habit.streak == 0) {
                stringResource(R.string.streak_none)
            } else {
                val text = when (habit.streakUnit) {
                    StreakUnit.DAYS -> R.plurals.streak_days
                    StreakUnit.WEEKS -> R.plurals.streak_weeks
                    StreakUnit.MONTHS -> R.plurals.streak_months
                }
                pluralStringResource(text, habit.streak, habit.streak)
            },
        )
    }
}

@Composable
private fun Detail(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, color = color, style = MaterialTheme.typography.bodySmall)

/** The days without are what counts here. When it happened today, only that does. With a limit, how much of it is used. */
@Composable
private fun AvoidStatus(habit: HabitRow) {
    val colors = MaterialTheme.colorScheme
    val happened = habit.mark == DayMark.OCCURRED
    if (habit.limit != null) {
        Text(
            limitText(habit.limit),
            color = if (happened) colors.onErrorContainer else if (habit.limit.over) colors.error else colors.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (habit.limit.over) FontWeight.Bold else null,
        )
        if (habit.streak > 0) {
            val length = when (habit.streakUnit) {
                StreakUnit.DAYS -> R.plurals.days
                StreakUnit.WEEKS -> R.plurals.weeks
                StreakUnit.MONTHS -> R.plurals.months_long
            }
            Detail(
                stringResource(R.string.within_limit, pluralStringResource(length, habit.streak, habit.streak)),
                if (happened) colors.onErrorContainer else colors.onSurfaceVariant,
            )
        }
        return
    }
    Text(
        if (happened) progressText(habit.type, habit.amount, habit.target, habit.unit)
        else pluralStringResource(R.plurals.days_without, habit.streak, habit.streak),
        color = if (happened) colors.onErrorContainer else if (habit.streak > 0) colors.primary else colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (happened || habit.streak > 0) FontWeight.Bold else null,
    )
}

/** With its sign, so that these habits are never taken for things to do. */
@Composable
fun AvoidHeading(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_avoid), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        Text(
            stringResource(R.string.to_avoid),
            modifier = Modifier.semantics { heading() },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun WeekDots(habit: HabitRow) {
    val week = habit.week
    // Today is left out of the summary: the check button already announces it.
    val past = week.dropLast(1)
    val summary = if (habit.type == HabitType.AVOID) {
        stringResource(
            R.string.week_summary_avoid,
            past.count { it == DayMark.CLEAN },
            past.count { it == DayMark.OCCURRED || it == DayMark.ALLOWED },
        )
    } else {
        stringResource(R.string.week_summary, past.count { it == DayMark.DONE }, past.count { it == DayMark.OPEN })
    }
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        past.forEach { Dot(it) }
        val colors = MaterialTheme.colorScheme
        Box(
            Modifier
                .size(17.dp)
                .border(
                    1.5.dp,
                    if (week.last() == DayMark.OCCURRED) colors.error else colors.primary,
                    if (habit.type == HabitType.AVOID) RoundedCornerShape(5.dp) else CircleShape,
                ),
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
            // Quiet squares, so that the day on which it happened stands out.
            DayMark.CLEAN -> Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(2.dp)))
            DayMark.ALLOWED -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
            DayMark.OPEN -> Box(Modifier.fillMaxSize().border(1.5.dp, muted, CircleShape))
            DayMark.OCCURRED -> Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error, RoundedCornerShape(2.dp)),
                tint = MaterialTheme.colorScheme.onError,
            )
            DayMark.SKIPPED -> Box(Modifier.size(5.dp).background(muted, CircleShape))
            DayMark.NOT_SCHEDULED, DayMark.FREE -> Box(Modifier.size(10.dp, 2.dp).background(muted.copy(alpha = 0.55f), CircleShape))
        }
    }
}

@Composable
private fun CheckButton(habit: HabitRow, compact: Boolean, modifier: Modifier, onCheck: (Boolean) -> Unit) {
    val done = habit.done
    val skipped = habit.skipped
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (done) colors.primary else colors.primary.copy(alpha = 0f), label = "fill")
    val outline by animateColorAsState(if (done) colors.primary else if (skipped) colors.outlineVariant else colors.outline, label = "outline")
    val state = stringResource(
        if (done) R.string.state_done else if (skipped) R.string.state_skipped else R.string.state_not_done,
    )
    Box(
        modifier = modifier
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

/**
 * For habits to avoid. Square, unlike every button that something is done with, and red once it happened, or happened too often.
 * A tap counts one more, a long press opens the number.
 */
@Composable
private fun AvoidButton(habit: HabitRow, compact: Boolean, modifier: Modifier, onTap: () -> Unit, onEnter: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val happened = habit.mark == DayMark.OCCURRED
    val counted = habit.amount > 0
    val shape = RoundedCornerShape(if (compact) 12.dp else 16.dp)
    val fill by animateColorAsState(if (happened) colors.error else colors.error.copy(alpha = 0f), label = "fill")
    val outline by animateColorAsState(if (happened) colors.error else if (counted) colors.primary else colors.outline, label = "outline")
    val state = progressText(habit.type, habit.amount, habit.target, habit.unit)
    Box(
        modifier = modifier
            .size(if (compact) 48.dp else 52.dp)
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.add_occurrence),
                onLongClickLabel = stringResource(R.string.enter_number),
                onLongClick = onEnter,
                onClick = onTap,
            )
            .padding(if (compact) 5.dp else 0.dp)
            .background(fill, shape)
            .border(2.dp, outline, shape)
            .semantics {
                contentDescription = habit.name
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        if (counted) {
            Text(
                stringResource(R.string.times_short, amountText(habit.amount)),
                modifier = Modifier.padding(horizontal = 7.dp).clearAndSetSemantics {},
                color = if (happened) colors.onError else colors.onSurface,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 20.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge,
            )
        } else {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.size(22.dp), tint = colors.onSurfaceVariant)
        }
    }
}

/**
 * Shows the amount, with a ring for the part of the target that was reached. A tap does [onTap] and a long press
 * [onEnter].
 */
@Composable
private fun CounterButton(habit: HabitRow, compact: Boolean, modifier: Modifier, onTap: () -> Unit, onEnter: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ring by animateFloatAsState(
        if (habit.skipped) 0f else (habit.amount / habit.target).coerceIn(0.0, 1.0).toFloat(),
        label = "ring",
    )
    val fill by animateColorAsState(if (habit.done) colors.primary else colors.primary.copy(alpha = 0f), label = "fill")
    val track = if (habit.skipped) colors.outlineVariant else colors.outline.copy(alpha = if (ring > 0) 0.4f else 1f)
    val state = if (habit.skipped) stringResource(R.string.state_skipped)
    else progressText(habit.type, habit.amount, habit.target, habit.unit)
    val enterLabel = stringResource(if (habit.type == HabitType.CHECKLIST) R.string.open_checklist else R.string.enter_number)
    Box(
        modifier = modifier
            .size(if (compact) 48.dp else 52.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (habit.type == HabitType.AMOUNT || habit.type == HabitType.CHECKLIST) enterLabel else stringResource(R.string.add_one),
                onLongClickLabel = enterLabel,
                onLongClick = onEnter,
                onClick = onTap,
            )
            .padding(if (compact) 5.dp else 0.dp)
            .background(fill, CircleShape)
            .drawBehind {
                val line = (if (ring > 0) 4.dp else 2.dp).toPx()
                val inset = Offset(line / 2, line / 2)
                val area = Size(size.width - line, size.height - line)
                if (!habit.done) drawArc(track, 0f, 360f, false, inset, area, style = Stroke(line))
                if (ring > 0) {
                    drawArc(colors.primary, -90f, 360f * ring, false, inset, area, style = Stroke(line, cap = StrokeCap.Round))
                }
            }
            .semantics {
                contentDescription = habit.name
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        if (habit.skipped || habit.amount == 0.0) {
            Icon(
                painterResource(
                    if (habit.skipped) R.drawable.ic_skip else if (habit.type == HabitType.CHECKLIST) R.drawable.ic_list else R.drawable.ic_add,
                ),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colors.onSurfaceVariant,
            )
        } else {
            Text(
                amountText(habit.amount),
                modifier = Modifier.padding(horizontal = 7.dp).clearAndSetSemantics {},
                color = if (habit.done) colors.onPrimary else colors.onSurface,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 18.sp),
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge,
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
                    HabitRow(1, "Read 20 minutes", listOf(done, done, open, done, done, done, open), 3, description = "In bed, before the light goes out"),
                    HabitRow(4, "Stretch", listOf(done, done, done, open, done, done, DayMark.SKIPPED), 2),
                    HabitRow(
                        5, "Drink water", listOf(done, done, open, done, done, done, open), 3,
                        HabitType.COUNT, 8.0, "glasses", HabitColor.BLUE, DayEntry.Amount(5.0, 8.0),
                    ),
                    HabitRow(
                        6, "Bite my nails", List(5) { DayMark.CLEAN } + DayMark.OCCURRED + DayMark.OCCURRED, 0,
                        HabitType.AVOID, color = HabitColor.RED, entry = DayEntry.Amount(2.0),
                    ),
                    HabitRow(
                        10, "Coffee after noon", List(4) { DayMark.CLEAN } + DayMark.ALLOWED + DayMark.CLEAN + DayMark.ALLOWED, 4, HabitType.AVOID,
                        color = HabitColor.TEAL, entry = DayEntry.Amount(1.0), limit = Limit(2, 3, LimitPeriod.WEEK), streakUnit = StreakUnit.WEEKS,
                    ),
                    HabitRow(9, "Sweets", List(3) { DayMark.CLEAN } + DayMark.OCCURRED + List(3) { DayMark.CLEAN }, 2, HabitType.AVOID, color = HabitColor.BLUE),
                    HabitRow(
                        7, "Swim", listOf(DayMark.FREE, done, DayMark.FREE, DayMark.FREE, done, DayMark.FREE, DayMark.FREE), 4,
                        goal = Goal(1, 3, StreakUnit.WEEKS), streakUnit = StreakUnit.WEEKS,
                    ),
                    HabitRow(
                        8, "Evening routine", listOf(done, done, open, done, done, done, open), 3, HabitType.CHECKLIST, 3.0,
                        entry = DayEntry.Amount(1.0, 3.0, setOf(1)), steps = listOf(Step(1, "Tidy up"), Step(2, "Teeth"), Step(3, "Plan tomorrow")),
                    ),
                    HabitRow(
                        2, "Write 200 words", listOf(done, done, off, off, done, done, done), 8,
                        progress = GoalProgress(14.0, 20.0, GoalPeriod.MONTH, 8), note = "Finished the second chapter",
                    ),
                ),
                notScheduled = listOf(HabitRow(3, "Long run", listOf(off, off, open, off, off, off, off), 0)),
                archived = emptyList(),
                shares = DayShares(LocalDate.of(2026, 12, 1)) { Share(listOf(3, 4, 2, 1, 0, 1, 2)[it.dayOfMonth % 7], 4) },
                star = listOf(StarPiece(HabitColor.SAFFRON, 0.0), StarPiece(HabitColor.BLUE, 0.6), StarPiece(HabitColor.GREEN, 0.3), StarPiece(HabitColor.SAFFRON, 1.0), StarPiece(HabitColor.GREEN, 1.0)),
            ),
            listState = rememberLazyListState(),
            options = HomeOptions(),
            categories = mapOf("Health" to HabitColor.GREEN, "Work" to HabitColor.BLUE),
            actions = HabitActions({}, {}, { _, _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}, {}, { _, _, _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}),
            onOptions = {},
            onOpenDay = {},
            onOpenStatistics = {},
            onOpenMosaic = {},
            onOpenSettings = {},
            onAdd = {},
        )
    }
}
