package de.robnice.navxs.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The Material "open with" move cross, split into its four arrows. While [animate] is true, every
 * ~5 s the arrows nudge outwards one after another: right, down, left, up.
 */
@Composable
internal fun EditModeArrowsIcon(
    tint: Color,
    animate: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val nudges = remember { List(ArrowDirection.entries.size) { Animatable(0f) } }
    LaunchedEffect(animate) {
        nudges.forEach { it.snapTo(0f) }
        if (!animate) return@LaunchedEffect
        delay(EditArrowsInitialDelayMillis)
        while (true) {
            // Each arrow starts moving out while the previous one is still returning.
            coroutineScope {
                ArrowDirection.entries.forEach { direction ->
                    val nudge = nudges[direction.ordinal]
                    launch {
                        nudge.animateTo(1f, tween(NudgeOutMillis, easing = FastOutSlowInEasing))
                        nudge.animateTo(0f, tween(NudgeBackMillis, easing = FastOutSlowInEasing))
                    }
                    delay(NudgeOutMillis.toLong())
                }
            }
            delay(EditArrowsIntervalMillis)
        }
    }
    Canvas(modifier = modifier.size(size)) {
        ArrowDirection.entries.forEach { direction ->
            drawArrow(direction, nudges[direction.ordinal].value, tint)
        }
    }
}

private fun DrawScope.drawArrow(direction: ArrowDirection, nudge: Float, color: Color) {
    val unit = size.minDimension / ViewportSize
    val shiftX = direction.dx * nudge * NudgeDistance
    val shiftY = direction.dy * nudge * NudgeDistance
    val path = Path()
    direction.outline.forEachIndexed { index, (x, y) ->
        val px = (x + shiftX) * unit
        val py = (y + shiftY) * unit
        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color)
}

/** Outlines taken from the Material "open_with" icon (24×24 viewport). */
internal enum class ArrowDirection(
    val dx: Float,
    val dy: Float,
    val outline: List<Pair<Float, Float>>
) {
    RIGHT(
        1f, 0f,
        listOf(23f to 12f, 18f to 7f, 18f to 10f, 15f to 10f, 15f to 14f, 18f to 14f, 18f to 17f)
    ),
    DOWN(
        0f, 1f,
        listOf(14f to 15f, 10f to 15f, 10f to 18f, 7f to 18f, 12f to 23f, 17f to 18f, 14f to 18f)
    ),
    LEFT(
        -1f, 0f,
        listOf(9f to 10f, 6f to 10f, 6f to 7f, 1f to 12f, 6f to 17f, 6f to 14f, 9f to 14f)
    ),
    UP(
        0f, -1f,
        listOf(10f to 9f, 14f to 9f, 14f to 6f, 17f to 6f, 12f to 1f, 7f to 6f, 10f to 6f)
    )
}

private const val ViewportSize = 24f
private const val NudgeDistance = 2.5f

private const val NudgeOutMillis = 140
private const val NudgeBackMillis = 160
private const val EditArrowsInitialDelayMillis = 3_000L
private const val EditArrowsIntervalMillis = 5_000L
