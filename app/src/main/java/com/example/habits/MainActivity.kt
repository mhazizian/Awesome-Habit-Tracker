package com.example.habits

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<TodayViewModel> {
        viewModelFactory {
            initializer { TodayViewModel((application as HabitsApplication).database.habitDao()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HabitsTheme {
                HabitsApp(viewModel)
            }
        }
    }
}

@Composable
private fun HabitsApp(viewModel: TodayViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var openHabitId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var showStatistics by rememberSaveable { mutableStateOf(false) }
    val todayListState = rememberLazyListState()

    DateChangeEffect(viewModel::refreshDate)

    // Blank for the moment it takes to read the saved habits.
    val loaded = state ?: return
    val open = loaded.histories.find { it.habit.id == openHabitId }

    if (showForm) {
        BackHandler { showForm = false }
        HabitFormScreen(
            habit = open?.habit,
            today = loaded.date,
            onSave = { name, weekdays, startDate ->
                if (open == null) {
                    viewModel.addHabit(name, weekdays, startDate)
                } else {
                    viewModel.editHabit(open.habit, name, weekdays, startDate)
                }
                showForm = false
            },
            onCancel = { showForm = false },
        )
    } else if (open != null) {
        BackHandler { openHabitId = null }
        HabitDetailsScreen(
            history = open,
            today = loaded.date,
            onBack = { openHabitId = null },
            onEdit = { showForm = true },
            onSetDone = { date, done -> viewModel.setDone(open.habit.id, date, done) },
            onSetArchived = { viewModel.setArchived(open.habit, it) },
            onDelete = {
                viewModel.deleteHabit(open.habit.id)
                openHabitId = null
            },
        )
    } else if (showStatistics) {
        BackHandler { showStatistics = false }
        StatisticsScreen(
            histories = loaded.histories,
            today = loaded.date,
            onBack = { showStatistics = false },
            onOpen = { openHabitId = it },
        )
    } else {
        TodayScreen(
            state = loaded.today,
            listState = todayListState,
            onSetDone = viewModel::setDone,
            onOpen = { openHabitId = it },
            onOpenStatistics = { showStatistics = true },
            onAdd = {
                openHabitId = null
                showForm = true
            },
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
