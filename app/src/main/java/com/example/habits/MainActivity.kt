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
    var adding by rememberSaveable { mutableStateOf(false) }

    DateChangeEffect(viewModel::refreshDate)

    if (adding) {
        BackHandler { adding = false }
        AddHabitScreen(
            onSave = { name, weekdays ->
                viewModel.addHabit(name, weekdays)
                adding = false
            },
            onCancel = { adding = false },
        )
    } else {
        TodayScreen(state = state, onSetDone = viewModel::setDone, onAdd = { adding = true })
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
