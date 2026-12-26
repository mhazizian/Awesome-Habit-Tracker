package com.example.habits

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/** @param empty what is not done yet, @param gap the lines between the pieces, @param corner what a whole day adds */
data class StarColors(val empty: Color, val gap: Color, val corner: Color, val frame: Color, private val dark: Boolean) {
    fun of(color: HabitColor) = if (dark) color.dark else color.light
}

@Composable
fun starColors(): StarColors = with(MaterialTheme.colorScheme) {
    StarColors(empty = outlineVariant, gap = background, corner = primaryContainer, frame = primary, dark = isSystemInDarkTheme())
}

/** The star of the day on screen. Its pieces fill slowly, and it turns once whenever [turns] grows. */
@Composable
fun GrowingStar(pieces: List<StarPiece>, turns: Int, modifier: Modifier = Modifier) {
    val colors = starColors()
    val filled = pieces.map { animateFloatAsState(it.fraction.toFloat(), tween(450), label = "piece") }
    val corners = animateFloatAsState(if (pieces.isWhole) 1f else 0f, tween(400, delayMillis = if (pieces.isWhole) 350 else 0), label = "corners")
    val angle = remember { Animatable(0f) }
    // Not again when it comes back on screen.
    val seen = remember { intArrayOf(turns) }
    LaunchedEffect(turns) {
        if (turns == seen[0]) return@LaunchedEffect
        seen[0] = turns
        delay(450)
        angle.snapTo(0f)
        angle.animateTo(360f, tween(900))
    }
    Canvas(modifier) { drawStar(pieces, colors, Offset.Zero, size.minDimension, { filled[it].value }, corners.value, angle.value) }
}

/** Points up, and touches the sides of its square, so that the filled corners of whole days join. */
fun DrawScope.drawStar(
    pieces: List<StarPiece>,
    colors: StarColors,
    at: Offset,
    side: Float,
    fraction: (Int) -> Float = { pieces[it].fraction.toFloat() },
    corners: Float = if (pieces.isWhole) 1f else 0f,
    angle: Float = 0f,
) {
    val middle = at + Offset(side / 2, side / 2)
    val points = starPoints(pieces.size)
    if (pieces.isEmpty()) return drawPath(starPath(0, 1, points, middle, side * 0.46f), colors.empty, style = Stroke(side * 0.025f))
    if (corners > 0) {
        // Slightly larger, because a thin line would show between two of them.
        val more = 0.5f
        drawRect(colors.corner.copy(alpha = corners), at - Offset(more, more), Size(side + 2 * more, side + 2 * more))
    }
    rotate(angle, middle) {
        for (index in pieces.indices) {
            val outline = starPath(index, pieces.size, points, middle, side / 2)
            drawPath(outline, colors.empty)
            val reached = fraction(index)
            if (reached > 0) drawPath(if (reached >= 1) outline else starPath(index, pieces.size, points, middle, side / 2 * reached), colors.of(pieces[index].color))
            drawPath(outline, colors.gap, style = Stroke(side * 0.02f))
        }
        if (corners > 0) drawPath(starPath(0, 1, points, middle, side * 0.15f * corners), colors.corner)
    }
}

/** For a day still to come. */
fun DrawScope.drawFutureStar(colors: StarColors, at: Offset, side: Float) =
    drawCircle(colors.empty, side * 0.07f, at + Offset(side / 2, side / 2))

/** One of [pieces] equal parts of a star, clockwise from the top. A star in one piece has no cut to its middle. */
private fun starPath(index: Int, pieces: Int, points: Int, middle: Offset, radius: Float) = Path().apply {
    val step = 2 * PI / points
    val inner = radius * (0.83 * cos(PI / points)).toFloat()
    fun at(point: Double, distance: Float) = middle + Offset((distance * sin(point * step)).toFloat(), (-distance * cos(point * step)).toFloat())
    val each = points / pieces
    val first = index * each
    at(first - 0.5, inner).let { moveTo(it.x, it.y) }
    for (point in first until first + each) {
        at(point.toDouble(), radius).let { lineTo(it.x, it.y) }
        at(point + 0.5, inner).let { lineTo(it.x, it.y) }
    }
    if (pieces > 1) lineTo(middle.x, middle.y)
    close()
}

/** Runs around the whole area from its upper start corner, with one piece for each of [days]. */
fun DrawScope.drawFrame(days: Int, kept: (day: Int) -> Boolean, colors: StarColors, line: Float) {
    val round = line * 3
    val edge = line / 2
    val right = size.width - edge
    val bottom = size.height - edge
    val outline = Path().apply {
        moveTo(edge + round, edge)
        lineTo(right - round, edge)
        quadraticTo(right, edge, right, edge + round)
        lineTo(right, bottom - round)
        quadraticTo(right, bottom, right - round, bottom)
        lineTo(edge + round, bottom)
        quadraticTo(edge, bottom, edge, bottom - round)
        lineTo(edge, edge + round)
        quadraticTo(edge, edge, edge + round, edge)
    }
    val measure = PathMeasure().apply { setPath(outline, false) }
    val each = measure.length / days
    scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
        for (day in 0 until days) {
            val piece = Path()
            measure.getSegment((day + 0.08f) * each, (day + 0.92f) * each, piece)
            drawPath(piece, if (kept(day)) colors.frame else colors.empty, style = Stroke(line))
        }
    }
}
