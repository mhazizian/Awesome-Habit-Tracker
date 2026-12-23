package com.example.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/** Every change is saved at once, so there is no save button. */
@Composable
fun ReorderScreen(habits: List<Habit>, onReorder: (habitIds: List<Long>) -> Unit, onBack: () -> Unit) {
    val order = remember { habits.toMutableStateList() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var draggedId by remember { mutableStateOf<Long?>(null) }
    /** How far the dragged habit is from its place in the list. */
    var offset by remember { mutableFloatStateOf(0f) }

    fun move(from: Int, to: Int) {
        // Without this the list would scroll along with its first visible habit.
        if (minOf(from, to) <= list.firstVisibleItemIndex) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        order.add(to, order.removeAt(from))
    }

    fun save() = onReorder(order.map { it.id })

    fun drag(delta: Float) {
        offset += delta
        val from = order.indexOfFirst { it.id == draggedId }
        val layout = list.layoutInfo
        // The layout is one frame behind after a move: wait for it.
        val item = layout.visibleItemsInfo.find { it.key == draggedId && it.index == from } ?: return
        val top = item.offset + offset
        val middle = top + item.size / 2
        val target = layout.visibleItemsInfo.find {
            it.key != draggedId && middle >= it.offset && middle < it.offset + it.size
        }
        if (target != null) {
            val newPlace = if (target.index > from) target.offset + target.size - item.size else target.offset
            offset += item.offset - newPlace
            move(from, target.index)
        }
        val beyond = when {
            top < layout.viewportStartOffset -> top - layout.viewportStartOffset
            top + item.size > layout.viewportEndOffset -> top + item.size - layout.viewportEndOffset
            else -> return
        }
        scope.launch { offset += list.scrollBy(beyond) }
    }

    fun endDrag() {
        draggedId = null
        offset = 0f
        save()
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
                itemsIndexed(order, key = { _, habit -> habit.id }) { index, habit ->
                    val place = if (habit.id == draggedId) {
                        Modifier.zIndex(1f).graphicsLayer {
                            translationY = offset
                            shadowElevation = 6.dp.toPx()
                        }
                    } else {
                        Modifier.animateItem()
                    }
                    ReorderRow(
                        name = habit.name,
                        onMoveUp = { move(index, index - 1); save() }.takeIf { index > 0 },
                        onMoveDown = { move(index, index + 1); save() }.takeIf { index < order.lastIndex },
                        modifier = place,
                        handle = Modifier.pointerInput(habit.id) {
                            detectVerticalDragGestures(
                                onDragStart = { draggedId = habit.id; offset = 0f },
                                onDragEnd = ::endDrag,
                                onDragCancel = ::endDrag,
                            ) { change, delta ->
                                change.consume()
                                drag(delta)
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
