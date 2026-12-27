package com.example.habits

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<TodayViewModel> {
        viewModelFactory {
            initializer {
                val app = application as HabitsApplication
                TodayViewModel(app.database.habitDao(), settings = app.settings.state, phoneLocale = app::phoneLocale)
            }
        }
    }

    private val backupViewModel by viewModels<BackupViewModel> {
        viewModelFactory { initializer { BackupViewModel(application as HabitsApplication) } }
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.inAppLanguage())

    override fun onStart() {
        super.onStart()
        val app = application as HabitsApplication
        app.watch()
        backupViewModel.copyIfDue()
        app.updates.checkIfDue()
    }

    // Not in onStart, which is skipped after the question about notifications: only then can the timer be shown.
    override fun onResume() {
        super.onResume()
        val app = application as HabitsApplication
        app.scope.launch { app.timer.check() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HabitsTheme {
                val app = application as HabitsApplication
                val settings by app.settings.state.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalAppSettings provides settings) {
                    HabitsApp(
                        viewModel, backupViewModel, app.homeOptions, app.timer, app.updates,
                        onSettings = app.settings::save,
                        onLanguage = {
                            saveAppLanguage(it)
                            // Later versions do this by themselves.
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recreate()
                            app.scope.launch { app.refresh(app.currentState()) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitsApp(
    viewModel: TodayViewModel,
    backupViewModel: BackupViewModel,
    optionsStore: HomeOptionsStore,
    timerStore: HabitTimerStore,
    updateStore: UpdateStore,
    onSettings: (AppSettings) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var openHabitId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    /** The habit in the form, or null for a new one. */
    var formHabitId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showReorder by rememberSaveable { mutableStateOf(false) }
    /** An earlier day opened on the Today screen, or null for today. */
    var earlierDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var savedPeriod by rememberSaveable { mutableStateOf(Period.MONTHS_3) }
    val period = savedPeriod.takeIf { it in Period.offered } ?: Period.MONTHS_3
    val options by optionsStore.state.collectAsStateWithLifecycle()
    val updates by updateStore.state.collectAsStateWithLifecycle()
    var showStatistics by rememberSaveable { mutableStateOf(false) }
    var statisticsCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showMosaic by rememberSaveable { mutableStateOf(false) }
    var mosaicCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val timer by timerStore.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    /** The habit and day for a new timer. */
    var timerHabitId by rememberSaveable { mutableStateOf<Long?>(null) }
    var timerDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var showTimer by rememberSaveable { mutableStateOf(false) }
    val todayListState = rememberLazyListState()
    var statisticsListState by remember { mutableStateOf(LazyListState()) }

    // The alarm for the end can be late, but not while the app is open.
    LaunchedEffect(timer) {
        val running = timer ?: return@LaunchedEffect
        if (running.length == null || running.since == null) return@LaunchedEffect
        delay(running.shown(System.currentTimeMillis()))
        // Not in this scope, because recording ends the timer, which cancels it.
        scope.launch { timerStore.check() }
    }

    DateChangeEffect(viewModel::refreshDate)

    val backup by backupViewModel.state.collectAsStateWithLifecycle()

    // Blank for the moment it takes to read the saved habits.
    val loaded = state ?: return
    LaunchedEffect(loaded.histories.isEmpty()) { if (loaded.histories.isNotEmpty()) backupViewModel.habitsSeen() }
    val shown = remember(loaded, options.category) { loaded.of(options.category) }
    fun find(habitId: Long?) = loaded.histories.find { it.habit.id == habitId }
    val open = find(openHabitId)
    fun edit(habitId: Long?) {
        formHabitId = habitId
        showForm = true
    }

    if (showForm) {
        BackHandler { showForm = false }
        val history = find(formHabitId)
        val habit = history?.habit
        HabitFormScreen(
            habit = habit,
            today = loaded.date,
            categories = loaded.categoryColors,
            // A new habit would otherwise not show up in the filtered list.
            category = options.category?.takeIf { it in loaded.categories }.orEmpty(),
            typeLocked = history != null && (history.amounts.isNotEmpty() || history.skipped.isNotEmpty()),
            reminders = history?.reminders.orEmpty(),
            nextStepId = history?.let { known -> (known.amounts.values.flatMap { it.steps } + known.habit.steps.map { it.id }).maxOrNull() }.let { (it ?: 0) + 1 },
            onSave = { new, color, reminders ->
                if (habit == null) viewModel.addHabit(new, color, reminders) else viewModel.editHabit(habit, new, color, reminders)
                showForm = false
            },
            onCancel = { showForm = false },
        )
    } else if (showTimer && (timer != null || find(timerHabitId) != null)) {
        BackHandler { showTimer = false }
        val date = timerDate ?: loaded.date
        val row = remember(loaded, date, timerHabitId) { loaded.on(date).scheduled.find { it.id == timerHabitId } }
        TimerScreen(
            row,
            timer,
            TimerActions(
                start = { length -> row?.let { timerStore.start(it, date, length) } },
                stop = timerStore::stop,
                goOn = timerStore::goOn,
                record = { scope.launch { timerStore.record() }; showTimer = false },
                discard = { timerStore.discard(); showTimer = false },
            ),
            onBack = { showTimer = false },
        )
    } else if (open != null) {
        BackHandler { openHabitId = null }
        val ids = remember(shown, options.order, options.byTime) {
            // Finishing a habit must not change what comes next, so where finished ones go is ignored here.
            val order = options.copy(finishedLast = false)
            with(shown.today) { order.sort(scheduled) + order.copy(byTime = false).sort(notScheduled) + archived }.map { it.id }
        }
        val index = ids.indexOf(open.habit.id)
        key(open.habit.id) {
            HabitDetailsScreen(
                history = open,
                today = loaded.date,
                period = period,
                onPeriod = { savedPeriod = it },
                onBack = { openHabitId = null },
                onEdit = { edit(open.habit.id) },
                onSetEntry = { date, entry -> viewModel.setEntry(open.habit.id, date, entry) },
                onSetArchived = { viewModel.setArchived(open.habit, it) },
                onDelete = {
                    viewModel.deleteHabit(open.habit.id)
                    openHabitId = null
                },
                onToggleStep = { date, step -> viewModel.toggleStep(open.habit.id, date, step, open.habit.steps.map { it.id }.toSet()) },
                onSetNote = { date, text -> viewModel.setNote(open.habit.id, date, text) },
                onNext = ids.getOrNull(index + 1)?.takeIf { index >= 0 }?.let { { openHabitId = it } },
                onPrevious = ids.getOrNull(index - 1)?.let { { openHabitId = it } },
            )
        }
    } else if (showReorder) {
        BackHandler { showReorder = false }
        val (archived, active) = loaded.histories.map { it.habit }.partition { it.archived }
        ReorderScreen(
            habits = active,
            onReorder = { ids -> viewModel.reorder(ids + archived.map { it.id }) },
            onBack = { showReorder = false },
        )
    } else if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(
            LocalAppSettings.current,
            loaded.date,
            onSettings,
            options,
            optionsStore::save,
            backup,
            with(backupViewModel) {
                BackupActions(
                    ::export, ::exportCsv, ::openImport, ::openUndo, ::confirmImport, ::cancelImport,
                    ::startWeekly, ::stopWeekly, ::messageShown, ::noPicker,
                )
            },
            pauses = loaded.pauses,
            pauseActions = PauseActions(viewModel::setPause, viewModel::deletePause, viewModel::endPause),
            updates = updates,
            updateActions = UpdateActions(updateStore::setAutomatic, updateStore::checkNow),
            onLanguage = onLanguage,
            onBack = { showSettings = false },
        )
    } else if (showMosaic) {
        BackHandler { showMosaic = false }
        MosaicScreen(
            histories = remember(loaded, mosaicCategory) { loaded.of(mosaicCategory).histories },
            today = loaded.date,
            categories = loaded.categoryColors,
            category = mosaicCategory?.takeIf { it in loaded.categories },
            onCategory = { mosaicCategory = it },
            onOpenDay = { day ->
                earlierDay = day.takeIf { it < loaded.date }
                showMosaic = false
                showStatistics = false
            },
            onBack = { showMosaic = false },
        )
    } else if (showStatistics) {
        BackHandler { showStatistics = false }
        StatisticsScreen(
            histories = remember(loaded, statisticsCategory) { loaded.of(statisticsCategory).histories },
            today = loaded.date,
            period = period,
            onPeriod = { savedPeriod = it },
            onBack = { showStatistics = false },
            onOpen = { openHabitId = it },
            onOpenDay = { day ->
                earlierDay = day.takeIf { it < loaded.date }
                showStatistics = false
            },
            onOpenMosaic = {
                mosaicCategory = statisticsCategory
                showMosaic = true
            },
            categories = loaded.categoryColors,
            category = statisticsCategory?.takeIf { it in loaded.categories },
            onCategory = { statisticsCategory = it },
            listState = statisticsListState,
        )
    } else {
        val day = earlierDay?.takeIf { it < loaded.date }
        BackHandler(enabled = day != null) { earlierDay = null }
        TodayScreen(
            state = remember(shown, day) { if (day == null) shown.today else shown.on(day) },
            options = options,
            listState = todayListState,
            categories = loaded.categoryColors,
            actions = HabitActions(
                open = { openHabitId = it },
                edit = { edit(it) },
                setEntry = viewModel::setEntry,
                addOne = viewModel::addOne,
                setArchived = { id, archived -> find(id)?.let { viewModel.setArchived(it.habit, archived) } },
                reorder = {
                    // The order made there would otherwise not be visible.
                    optionsStore.save(options.copy(order = HabitOrder.OWN))
                    showReorder = true
                },
                move = { ids ->
                    optionsStore.save(options.copy(order = HabitOrder.OWN))
                    viewModel.reorder(loaded.histories.map { it.habit.id }.rearranged(ids) { it })
                },
                toggleStep = viewModel::toggleStep,
                setNote = viewModel::setNote,
                openTimer = { id, date ->
                    timerHabitId = id
                    timerDate = date
                    showTimer = true
                },
                endPause = viewModel::endPause,
            ),
            onOptions = optionsStore::save,
            onOpenDay = { earlierDay = it.takeIf { it < loaded.date } },
            onOpenStatistics = {
                statisticsCategory = options.category
                statisticsListState = LazyListState()
                showStatistics = true
            },
            onOpenMosaic = {
                mosaicCategory = options.category
                showMosaic = true
            },
            onOpenSettings = {
                updateStore.forgetResult()
                showSettings = true
            },
            onAdd = { edit(null) },
            timer = timer,
            newVersion = updates.announced,
            onDismissVersion = updateStore::dismiss,
            backup = backup,
            copyActions = CopyActions(
                backupViewModel::startWeekly, backupViewModel::closeReminder, backupViewModel::messageShown, backupViewModel::noPicker,
            ),
        )
    }
}

/** Checks the date when the app becomes visible, every minute while it stays visible, and when the clock is changed. */
@Composable
private fun DateChangeEffect(onCheck: () -> Unit) {
    val context = LocalContext.current
    LifecycleStartEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onCheck()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onCheck()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
}
