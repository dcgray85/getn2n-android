package com.dcgray.getn2n.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Small marks drawn in place of the iOS app's SF Symbols, so the app needs
// no icon library.

/** A check in a filled circle, like iOS's checkmark.circle.fill. */
@Composable
fun CheckBadge(size: Dp, modifier: Modifier = Modifier, color: Color = InTune) {
    Canvas(modifier.size(size)) {
        drawCircle(color)
        // A thin light ring, so the badge stands off whatever it overlaps.
        drawCircle(Color.White, style = Stroke(this.size.minDimension * 0.08f))
        drawPath(
            Path().apply {
                moveTo(this@Canvas.size.width * 0.29f, this@Canvas.size.height * 0.52f)
                lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.67f)
                lineTo(this@Canvas.size.width * 0.72f, this@Canvas.size.height * 0.36f)
            },
            Color.White,
            style = Stroke(this.size.minDimension * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** A plain check, for the selected item of a menu. */
@Composable
fun CheckMark(modifier: Modifier = Modifier, size: Dp = 18.dp, color: Color = Primary) {
    Canvas(modifier.size(size)) {
        drawPath(
            Path().apply {
                moveTo(this@Canvas.size.width * 0.18f, this@Canvas.size.height * 0.52f)
                lineTo(this@Canvas.size.width * 0.40f, this@Canvas.size.height * 0.74f)
                lineTo(this@Canvas.size.width * 0.84f, this@Canvas.size.height * 0.26f)
            },
            color,
            style = Stroke(this.size.minDimension * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Up and down chevrons, like iOS's chevron.up.chevron.down: "this opens a menu". */
@Composable
fun UpDownChevrons(modifier: Modifier = Modifier, color: Color = Primary) {
    Canvas(modifier.size(width = 9.dp, height = 14.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        fun chevron(a: Offset, b: Offset, c: Offset) {
            drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y) }, color,
                     style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        chevron(Offset(stroke, h * 0.36f), Offset(w / 2, stroke), Offset(w - stroke, h * 0.36f))
        chevron(Offset(stroke, h * 0.64f), Offset(w / 2, h - stroke), Offset(w - stroke, h * 0.64f))
    }
}

/** A note beside the lines of a list, like iOS's music.note.list: "songs". */
@Composable
fun NoteList(modifier: Modifier = Modifier, size: Dp = 22.dp, color: Color = Primary) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val line = s * 0.09f
        for (y in listOf(0.24f, 0.44f, 0.64f)) {
            drawLine(color, Offset(s * 0.06f, s * y), Offset(s * 0.42f, s * y), line, StrokeCap.Round)
        }
        drawCircle(color, radius = s * 0.14f, center = Offset(s * 0.60f, s * 0.80f))
        drawPath(
            Path().apply {
                moveTo(s * 0.70f, s * 0.80f)
                lineTo(s * 0.70f, s * 0.20f)
                lineTo(s * 0.92f, s * 0.13f)
                lineTo(s * 0.92f, s * 0.30f)
                lineTo(s * 0.70f, s * 0.37f)
            },
            color,
            style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
