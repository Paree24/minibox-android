package com.pastel.minibox.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Where the step editors are scrolled to (as the roll's view): `top` is the first step in view, fractional while it
    moves. The view never follows the playhead. */
class StepView {
    var top by mutableFloatStateOf(0f)
    fun clamp(rows: Int, total: Int) { top = top.coerceIn(0f, max(0f, (total - rows).toFloat())) }
}

/** The step a point on the grid lands on: its row from the top of the view. */
fun StepView.stepAt(y: Float, rowH: Float, total: Int) = floor(top + y / rowH).toInt().coerceIn(0, max(0, total - 1))

/**
 * The step editors scroll as the roll does: drag the step numbers (the strip `labelW` wide at the left), or two fingers
 * anywhere. Goes before the editor's own touch handling; what it takes is consumed, and the editor leaves it alone.
 */
fun Modifier.stepScroll(view: StepView, rows: Int, total: () -> Int, labelW: Dp) = pointerInput(view, rows) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val rh = size.height / rows.toFloat()
        fun move(dy: Float) { view.top = (view.top - dy / rh).coerceIn(0f, max(0f, (total() - rows).toFloat())) }
        if (down.position.x < labelW.toPx()) {   // the step numbers: a drag scrolls
            down.consume()
            var last = down.position.y
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                e.changes.forEach { it.consume() }
                if (!c.pressed) break
                move(c.position.y - last); last = c.position.y
            }
            return@awaitEachGesture
        }
        // two fingers: a pan (and the rest of that touch edits nothing)
        var last = Float.NaN
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = e.changes.filter { it.pressed }
            if (pressed.isEmpty()) break
            if (pressed.size >= 2) {
                val y = pressed.map { it.position.y }.average().toFloat()
                if (!last.isNaN()) move(y - last)
                last = y
            }
            if (!last.isNaN()) e.changes.forEach { it.consume() }
        }
    }
}

/** A touch the scroll took (a second finger): the editor's gesture stops there. */
fun scrolled(changes: List<PointerInputChange>) = changes.any { it.isConsumed } || changes.count { it.pressed } > 1

/** The rows in view, `rows` to the height, placed by the scroll; `row` draws step s. */
@Composable
fun StepRows(view: StepView, rows: Int, total: Int, row: @Composable (s: Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val rh = maxHeight / rows
        val rhPx = with(LocalDensity.current) { rh.toPx() }
        val first by remember(view) { derivedStateOf { floor(view.top).toInt() } }
        for (s in first until min(total, first + rows + 1)) key(s) {
            Box(Modifier.offset { IntOffset(0, ((s - view.top) * rhPx).roundToInt()) }.fillMaxWidth().height(rh)) { row(s) }
        }
    }
}
