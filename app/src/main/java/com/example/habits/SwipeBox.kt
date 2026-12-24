package com.example.habits

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Content that can be swiped sideways to do something, and then slides back.
 * A direction without an action does not move. Screen readers need another way to do the same.
 *
 * @param actAfter does it only once the content is back in place, so that a reaction of the content can be seen
 * @param behind drawn under the content while it is moved, towards the end or the start.
 */
@Composable
fun SwipeBox(
    onSwipeToEnd: (() -> Unit)?,
    onSwipeToStart: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actAfter: Boolean = false,
    behind: @Composable (toEnd: Boolean) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val trigger = with(density) { 88.dp.toPx() }
    val fling = with(density) { 900.dp.toPx() }
    val scope = rememberCoroutineScope()
    // Positive is towards the end, also in right-to-left layouts.
    var offset by remember { mutableFloatStateOf(0f) }
    var slideBack by remember { mutableStateOf<Job?>(null) }
    val direction by remember { derivedStateOf { offset.compareTo(0f) } }

    val dragState = rememberDraggableState { delta ->
        offset = (offset + delta).coerceIn(
            if (onSwipeToStart == null) 0f else -trigger * 1.4f,
            if (onSwipeToEnd == null) 0f else trigger * 1.4f,
        )
    }
    Box(
        modifier.draggable(
            state = dragState,
            orientation = Orientation.Horizontal,
            reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
            onDragStarted = { slideBack?.cancel() },
            onDragStopped = { velocity ->
                val flung = abs(velocity) > fling && abs(offset) > trigger / 3 && velocity * offset > 0
                val swiped = abs(offset) >= trigger || flung
                val action = if (offset > 0) onSwipeToEnd else onSwipeToStart
                val act = { if (swiped) action?.invoke() }
                slideBack = scope.launch {
                    try {
                        if (actAfter) animate(offset, 0f, animationSpec = tween(180)) { value, _ -> offset = value }
                        else animate(offset, 0f) { value, _ -> offset = value }
                    } finally {
                        // Also when the next swipe already began.
                        if (actAfter) act()
                    }
                }
                if (!actAfter) act()
            },
        ),
    ) {
        if (direction != 0) Box(Modifier.matchParentSize()) { behind(direction > 0) }
        Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
    }
}
