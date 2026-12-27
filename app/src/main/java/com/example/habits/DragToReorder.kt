package com.example.habits

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Puts the ones in [order] into that order, using only the places that they already have. All others stay. */
fun <T> List<T>.rearranged(order: List<Long>, id: (T) -> Long): List<T> {
    val places = order.withIndex().associate { it.value to it.index }
    val moved = filter { id(it) in places }.sortedBy { places.getValue(id(it)) }.iterator()
    return map { if (id(it) in places) moved.next() else it }
}

/** Moves a row of [list] among some of the others. The keys of the rows are the ids of their habits. */
@Stable
class DragToReorder(private val list: LazyListState, private val scope: CoroutineScope) {
    var draggedId by mutableStateOf<Long?>(null)
        private set

    /** How far the dragged row is from its place in the list. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** The rows it can move among. After the drag it stays until the list itself has that order, see [forget]. */
    private var order by mutableStateOf(emptyList<Long>())
    private var before = emptyList<Long>()

    fun start(id: Long, among: List<Long>) {
        draggedId = id
        offset = 0f
        order = among
        before = among
    }

    /** What the list must show. */
    fun <T> arrange(rows: List<T>, id: (T) -> Long): List<T> = if (order.isEmpty()) rows else rows.rearranged(order, id)

    fun drag(delta: Float) {
        val id = draggedId ?: return
        offset += delta
        val layout = list.layoutInfo
        val rows = layout.visibleItemsInfo.filter { it.key in order }
        // The layout is one frame behind after a move: wait for it.
        val shown = rows.map { it.key }
        if (shown != order.filter { it in shown }) return
        val item = rows.find { it.key == id } ?: return
        val top = item.offset + offset
        val middle = top + item.size / 2
        val target = rows.find { it.key != id && middle >= it.offset && middle < it.offset + it.size }
        if (target != null) {
            val newPlace = if (target.index > item.index) target.offset + target.size - item.size else target.offset
            offset += item.offset - newPlace
            // Without this the list would scroll along with its first visible row.
            if (minOf(item.index, target.index) <= list.firstVisibleItemIndex) {
                list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            }
            val to = order.indexOf(target.key)
            order = (order - id).toMutableList().apply { add(to, id) }
        }
        // Only as long as there is a place to go to.
        val beyond = when {
            top < layout.viewportStartOffset && id != order.first() -> top - layout.viewportStartOffset
            top + item.size > layout.viewportEndOffset && id != order.last() -> top + item.size - layout.viewportEndOffset
            else -> return
        }
        scope.launch { offset += list.scrollBy(beyond) }
    }

    /** Returns the new order, or null when it is the old one. */
    fun end(): List<Long>? {
        draggedId = null
        offset = 0f
        return order.takeIf { it != before }.also { if (it == null) forget() }
    }

    /** Call when the list has a new order of its own. Does nothing during a drag. */
    fun forget() {
        if (draggedId == null) order = emptyList()
    }
}

/** For the row of the habit with this [id]. */
fun Modifier.movedBy(drag: DragToReorder, id: Long, scope: LazyItemScope): Modifier = if (id != drag.draggedId) with(scope) { animateItem() } else {
    zIndex(1f).graphicsLayer {
        translationY = drag.offset
        shadowElevation = 6.dp.toPx()
    }
}

@Composable
fun rememberDragToReorder(list: LazyListState): DragToReorder {
    val scope = rememberCoroutineScope()
    return remember(list) { DragToReorder(list, scope) }
}
