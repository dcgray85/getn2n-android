package com.dcgray.getn2n.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The dial grows no wider than this. */
internal val DialMaxWidth = 420.dp

/**
 * A tuner's dial, as in the iOS app: an arc from -50 to +50 cents with a
 * needle that pivots from the bottom. Flat swings left, sharp swings right,
 * and a green band at the top marks in tune. Twice as wide as it's tall: it
 * fills the width, or less if the height is limited.
 *
 * [resting]: nothing is being heard. The needle rests at 0, faint, so the
 * dial is there but doesn't claim a reading (or look in tune).
 */
@Composable
fun Dial(
    cents: Double,
    inTune: Boolean,
    resting: Boolean,
    modifier: Modifier = Modifier,
    /** Half-width of the green band, matching TunerKit's in-tune window. */
    inTuneCents: Double = 2.0,
) {
    val angle by animateFloatAsState(DialScale.degrees(cents), tween(200), label = "needle")
    val needleColor by animateColorAsState(
        when {
            resting -> Primary.copy(alpha = 0.2f)
            inTune -> InTune
            else -> OutOfTune
        },
        tween(200), label = "needle colour",
    )
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 12.sp, color = Secondary, fontFeatureSettings = "tnum")
    val accidentalStyle = TextStyle(fontSize = 22.sp, color = Secondary)

    // The cents text says the same thing, so the dial is hidden from TalkBack.
    Canvas(modifier.widthIn(max = DialMaxWidth).aspectRatio(2f).clearAndSetSemantics {}) {
        val dial = DialGeometry(size, density)

        // Ticks every 5 cents; longer at every 25, longest at 0.
        for (mark in -50..50 step 5) {
            val length = when {
                mark == 0 -> 20.dp
                mark % 25 == 0 -> 14.dp
                else -> 7.dp
            }.toPx()
            drawLine(Primary.copy(alpha = 0.55f), dial.point(mark.toDouble(), dial.radius),
                     dial.point(mark.toDouble(), dial.radius - length),
                     strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        }

        // The in-tune band: a short arc either side of 0, just outside the ticks.
        val bandRadius = dial.radius + 3.dp.toPx()
        val halfSweep = DialScale.degrees(inTuneCents)
        drawArc(InTune, startAngle = -90f - halfSweep, sweepAngle = 2 * halfSweep, useCenter = false,
                topLeft = dial.pivot - Offset(bandRadius, bandRadius), size = Size(2 * bandRadius, 2 * bandRadius),
                style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))

        for (mark in listOf(-50, -25, 0, 25, 50)) {
            val text = if (mark > 0) "+$mark" else "$mark"
            drawCentred(textMeasurer, text, labelStyle, dial.point(mark.toDouble(), dial.radius + 14.dp.toPx()))
        }
        drawCentred(textMeasurer, "♭", accidentalStyle, dial.point(-DialScale.RANGE, dial.radius * 0.55f))
        drawCentred(textMeasurer, "♯", accidentalStyle, dial.point(DialScale.RANGE, dial.radius * 0.55f))

        // The needle, pivoting at the bottom.
        val length = dial.radius - 6.dp.toPx()
        rotate(angle, pivot = dial.pivot) {
            drawLine(needleColor, dial.pivot, dial.pivot - Offset(0f, length),
                     strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        }
        drawCircle(OutOfTune, radius = 8.dp.toPx(), center = dial.pivot)
    }
}

/** The dial's scale: how cents map to angles. */
object DialScale {
    /** Cents at each end of the dial. */
    const val RANGE = 50.0

    /** Degrees from straight up to either end of the dial. */
    const val SWEEP = 60.0

    /** The needle's angle from straight up, clockwise: flat is negative. Pinned beyond ±50 cents. */
    fun degrees(cents: Double): Float = (cents.coerceIn(-RANGE, RANGE) / RANGE * SWEEP).toFloat()
}

/** Where the dial sits: pivot at the bottom middle, arc as big as fits with room for the labels. */
private class DialGeometry(size: Size, density: Float) {
    val pivot = Offset(size.width / 2, size.height - 8 * density)
    val radius: Float

    init {
        val labelRoom = 30 * density
        val fitsHeight = pivot.y - labelRoom
        val fitsWidth = (size.width / 2 - labelRoom) / sin(Math.toRadians(DialScale.SWEEP)).toFloat()
        radius = maxOf(0f, min(fitsHeight, fitsWidth))
    }

    /** The point [radius] from the pivot, in the direction of [cents]. */
    fun point(cents: Double, radius: Float): Offset {
        val radians = Math.toRadians(DialScale.degrees(cents).toDouble())
        return Offset(pivot.x + radius * sin(radians).toFloat(), pivot.y - radius * cos(radians).toFloat())
    }
}

private fun DrawScope.drawCentred(
    measurer: androidx.compose.ui.text.TextMeasurer, text: String, style: TextStyle, centre: Offset,
) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = centre - Offset(layout.size.width / 2f, layout.size.height / 2f))
}
