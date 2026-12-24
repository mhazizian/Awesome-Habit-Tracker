package com.example.habits

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How much of the category's colour stays on a row while its habit is done. */
const val TINT = 0.17f

/** How much of it there is while it spreads. Little enough that the text stays readable, see the unit test. */
const val WASH = 0.33f

/** How a row answers to what the user just did. */
enum class Reaction {
    /** Also for taking something back. */
    NONE,

    /** A part was done, or something to avoid happened within its limit. */
    STEP,
    DONE,

    /** Something to avoid happened. The only one that shakes. */
    SLIP,
}

fun reaction(before: HabitRow, after: HabitRow): Reaction = when {
    after.amount <= before.amount && !(after.done && !before.done) -> Reaction.NONE
    after.mark == DayMark.OCCURRED -> Reaction.SLIP
    after.done && !before.done -> Reaction.DONE
    else -> Reaction.STEP
}

/**
 * What the user did on the Today screen a moment ago. Only that is answered: a change by a widget, a reminder or
 * another day on screen is just shown.
 */
@Stable
class Ticks(private val scope: CoroutineScope) {
    private val times = mutableMapOf<Long, Long>()
    private val held = mutableStateMapOf<Long, Boolean>()
    private val releases = mutableMapOf<Long, Job>()

    /** Call before recording something. The row then stays in its place until its reaction was seen. */
    fun expect(row: HabitRow) {
        times[row.id] = SystemClock.uptimeMillis()
        if (!scope.hasMotion) return
        if (row.id !in held) held[row.id] = row.finished
        releases[row.id]?.cancel()
        releases[row.id] = scope.launch {
            delay(HOLD)
            held -= row.id
        }
    }

    /** Call before taking something back. */
    fun forget(habitId: Long) {
        times -= habitId
    }

    fun isExpected(habitId: Long) = times[habitId]?.let { SystemClock.uptimeMillis() - it < RECENT } == true

    val isAnyExpected get() = times.keys.any(::isExpected)

    /** Like [HabitRow.finished], but only after the reaction, for everything that moves or hides a row. */
    fun isFinished(row: HabitRow) = held[row.id] ?: row.finished

    private companion object {
        const val HOLD = 750L
        const val RECENT = 1500L
    }
}

/** False when animations are removed on the phone. */
private val CoroutineScope.hasMotion get() = coroutineContext[MotionDurationScale]?.scaleFactor != 0f

/** What moves on one row. Everything rests unless the user just did something. */
@Stable
class RowMotion {
    private val spread = Animatable(0f)
    private val wash = Animatable(0f)
    private val flash = Animatable(0f)
    private val shift = Animatable(0f)
    private val pop = Animatable(1f)

    val scale get() = pop.value

    /** Sideways, in dp. */
    val offset get() = shift.value

    /** While the row is mostly red, its text needs the colours for that. */
    val isFlashing by derivedStateOf { flash.value > 0.5f }

    /** While the strong colour is there, grey text would be too pale. */
    val isWashing by derivedStateOf { wash.value > 0.1f }

    suspend fun play(reaction: Reaction) = coroutineScope {
        when (reaction) {
            Reaction.NONE -> {
                launch { wash.animateTo(0f) }
                launch { flash.animateTo(0f) }
                launch { shift.animateTo(0f) }
                launch { pop.animateTo(1f) }
            }
            Reaction.STEP -> launch { popTo(1.12f, 180) }
            Reaction.DONE -> {
                launch { popTo(1.25f, 320) }
                launch {
                    spread.snapTo(0f)
                    wash.snapTo(1f)
                    spread.animateTo(1f, tween(350))
                    wash.animateTo(0f, tween(300))
                }
            }
            Reaction.SLIP -> {
                launch { popTo(1.25f, 320) }
                launch {
                    flash.snapTo(1f)
                    flash.animateTo(0f, tween(400, delayMillis = 320))
                }
                launch {
                    shift.animateTo(
                        0f,
                        keyframes {
                            durationMillis = SHAKE
                            // Three times to each side, less every time.
                            for (swing in 0..5) (if (swing % 2 == 0) -1 else 1) * 9f * (1 - swing / 6f) at SHAKE * (swing + 1) / 7 using LinearEasing
                        },
                    )
                }
            }
        }
    }

    private suspend fun popTo(size: Float, millis: Int) {
        pop.animateTo(1f, keyframes { durationMillis = millis; size at millis / 2 })
    }

    /** Behind the content of the row. The colour comes from the button, whose middle is [button] dp before the end. */
    fun DrawScope.drawReaction(color: Color, alarm: Color, button: Float) {
        if (wash.value > 0) {
            val middle = button.dp.toPx()
            val x = if (layoutDirection == LayoutDirection.Rtl) middle else size.width - middle
            clipRect { drawCircle(color.copy(alpha = WASH * wash.value), lerp(20.dp.toPx(), size.width, spread.value), Offset(x, size.height / 2)) }
        }
        if (flash.value > 0) drawRect(alarm.copy(alpha = flash.value))
    }

    private companion object {
        const val SHAKE = 340
    }
}

/** Plays when [habit] changed because of what the user just did, but not when [date] did. */
@Composable
fun rememberRowMotion(habit: HabitRow, date: LocalDate, ticks: Ticks): RowMotion {
    val motion = remember { RowMotion() }
    val view = LocalView.current
    // Not in the effect itself, which ends whenever anything about the habit changes.
    val scope = rememberCoroutineScope()
    val shown = remember(date) { arrayOf(habit) }
    LaunchedEffect(habit, date) {
        val before = shown[0]
        shown[0] = habit
        if (before.entry == habit.entry) return@LaunchedEffect
        val reaction = if (ticks.isExpected(habit.id)) reaction(before, habit) else Reaction.NONE
        scope.launch { view.vibrate(reaction) }
        if (scope.hasMotion) scope.launch { motion.play(reaction) }
    }
    return motion
}

/** Follows the phone's setting for vibration when touching, and needs no permission. */
private suspend fun View.vibrate(reaction: Reaction) {
    when (reaction) {
        Reaction.NONE -> Unit
        Reaction.STEP -> performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        Reaction.DONE -> performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
        )
        Reaction.SLIP -> {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            delay(110)
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }
}
