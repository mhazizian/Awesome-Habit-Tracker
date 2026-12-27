package com.example.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Every change is saved at once, so there is no save button. */
@Composable
fun ReorderScreen(habits: List<Habit>, onReorder: (habitIds: List<Long>) -> Unit, onBack: () -> Unit) {
    var order by remember { mutableStateOf(habits) }
    val list = rememberLazyListState()
    val drag = rememberDragToReorder(list)

    fun save(habits: List<Habit>) {
        order = habits
        onReorder(habits.map { it.id })
    }

    fun move(from: Int, to: Int) = save(order.toMutableList().apply { add(to, removeAt(from)) })

    fun endDrag() {
        val shown = drag.arrange(order) { it.id }
        if (drag.end() != null) save(shown)
        drag.forget()
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 18.dp)) {
                Text(
                    stringResource(R.string.reorder),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    stringResource(R.string.reorder_help),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            LazyColumn(Modifier.weight(1f), state = list) {
                itemsIndexed(drag.arrange(order) { it.id }, key = { _, habit -> habit.id }) { index, habit ->
                    ReorderRow(
                        name = habit.name,
                        onMoveUp = { move(index, index - 1) }.takeIf { index > 0 },
                        onMoveDown = { move(index, index + 1) }.takeIf { index < order.lastIndex },
                        modifier = Modifier.movedBy(drag, habit.id, this),
                        handle = Modifier.pointerInput(habit.id) {
                            detectVerticalDragGestures(
                                onDragStart = { drag.start(habit.id, order.map { it.id }) },
                                onDragEnd = ::endDrag,
                                onDragCancel = ::endDrag,
                            ) { change, delta ->
                                change.consume()
                                drag.drag(delta)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReorderRow(
    name: String,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier,
    handle: Modifier,
) {
    val description = stringResource(R.string.move_habit, name)
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                name.isolated(),
                modifier = Modifier.weight(1f).padding(start = 24.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            Box(
                handle.size(52.dp).semantics {
                    contentDescription = description
                    customActions = listOfNotNull(
                        onMoveUp?.let { CustomAccessibilityAction(up) { it(); true } },
                        onMoveDown?.let { CustomAccessibilityAction(down) { it(); true } },
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_drag),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
