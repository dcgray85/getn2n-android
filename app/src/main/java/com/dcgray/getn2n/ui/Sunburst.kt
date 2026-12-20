package com.dcgray.getn2n.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.roundToInt

/**
 * A sunburst like a cherry-burst guitar finish: bare maple in the middle,
 * going amber, then red, to a deep oxblood at the edges, with faint wood
 * grain showing through. The iOS app's SunburstBackground, drawn the same way.
 *
 * It's painted once per size into a bitmap, so the needle's animation
 * doesn't redraw the grain every frame.
 */
@Composable
fun SunburstBackground(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .drawWithCache {
                val bitmap = paintSunburst(size.width.roundToInt(), size.height.roundToInt(), density)
                    .asImageBitmap()
                onDrawBehind { drawImage(bitmap) }
            }
    )
}

private object Sunburst {
    /** Colour stops, centre to edge: maple, honey, amber, red, deep red, oxblood. */
    val colors = intArrayOf(
        rgb(0.94, 0.77, 0.55), rgb(0.89, 0.65, 0.40), rgb(0.80, 0.42, 0.22),
        rgb(0.62, 0.17, 0.10), rgb(0.36, 0.06, 0.05), rgb(0.18, 0.03, 0.03),
    )
    val stops = floatArrayOf(0f, 0.30f, 0.52f, 0.72f, 0.88f, 1f)

    /**
     * The gradient ends 0.75 of the way across each axis from the centre,
     * so it's an ellipse the screen's shape, as iOS's EllipticalGradient.
     */
    const val END_RADIUS_FRACTION = 0.75f

    /** The grain's strength over the gradient (multiplied in). */
    const val GRAIN_OPACITY = 0.09

    /** The darker lines of the grain: a warm brown. */
    val grainColor = rgb(0.36, 0.20, 0.09)

    fun rgb(r: Double, g: Double, b: Double): Int =
        android.graphics.Color.rgb((r * 255).roundToInt(), (g * 255).roundToInt(), (b * 255).roundToInt())
}

private fun paintSunburst(width: Int, height: Int, density: Float): Bitmap {
    val bitmap = createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
    val canvas = android.graphics.Canvas(bitmap)
    val cx = width / 2f
    val cy = height / 2f

    // A circular gradient, stretched vertically into the screen's ellipse.
    val gradient = RadialGradient(cx, cy, Sunburst.END_RADIUS_FRACTION * width.coerceAtLeast(1),
                                  Sunburst.colors, Sunburst.stops, Shader.TileMode.CLAMP)
    gradient.setLocalMatrix(Matrix().apply { setScale(1f, height.toFloat() / width.coerceAtLeast(1), cx, cy) })
    canvas.drawPaint(Paint().apply { shader = gradient })

    // The grain, multiplied in so it darkens what's under it: plain on the
    // light maple, nearly lost in the dark red, like grain under a tinted
    // finish. Drawn on white in a layer (white multiplies to no change), at
    // the grain's opacity, so the layer stays opaque for the multiply.
    canvas.saveLayer(null, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) })
    canvas.drawColor(android.graphics.Color.WHITE)
    drawWoodGrain(canvas, width / density, height / density, density)
    canvas.restore()
    return bitmap
}

/**
 * Lengthwise wood grain: wavy, nearly parallel lines with uneven spacing and
 * weight. Neighbouring lines share most of their wave, as real grain does.
 * From a fixed seed, with the same random draws in the same order as the iOS
 * app, so it looks the same every launch, and on both phones. Laid out in dp.
 */
private fun drawWoodGrain(canvas: android.graphics.Canvas, widthDp: Float, heightDp: Float, density: Float) {
    val random = SeededRandom(0x6D61_706C_65uL)    // "maple"
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        // Soft, like grain under a finish, not ink.
        maskFilter = BlurMaskFilter(0.7f * density, BlurMaskFilter.Blur.NORMAL)
    }
    fun stroke(path: Path, widthDp: Double, strength: Double) {
        paint.color = Sunburst.grainColor
        paint.alpha = (strength * Sunburst.GRAIN_OPACITY * 255).roundToInt()
        paint.strokeWidth = (widthDp * density).toFloat()
        canvas.drawPath(path, paint)
    }

    var x = -24.0
    while (x < widthDp + 24) {
        val weight = random.next(0.4, 1.8)
        val strength = random.next(0.2, 1.0)
        val phase = random.next(0.0, 2 * PI)
        val wobble = random.next(0.2, 1.0)
        // Now and then a broad, faint band, like a growth ring.
        val band = if (random.next(0.0, 1.0) < 0.18) random.next(5.0, 14.0) to random.next(0.15, 0.35) else null

        val path = Path()
        var y = -12.0
        path.moveTo(((x + drift(x, y, phase, wobble)) * density).toFloat(), (y * density).toFloat())
        while (y < heightDp + 12) {
            y += 8
            path.lineTo(((x + drift(x, y, phase, wobble)) * density).toFloat(), (y * density).toFloat())
        }
        band?.let { (bandWidth, bandStrength) -> stroke(path, bandWidth, bandStrength) }
        stroke(path, weight, strength)

        // Tight lines in places, open in others.
        x += random.next(2.5, 12.0)
    }
}

/**
 * How far a grain line at [x] has wandered sideways at height [y]. The first
 * wave is shared by neighbours (it changes slowly with x); the second is each
 * line's own wiggle, small and slow so lines don't cross.
 */
private fun drift(x: Double, y: Double, phase: Double, wobble: Double): Double {
    val shared = 9 * sin(y / 170 + x / 110) + 4 * sin(y / 61 + x / 47)
    val own = wobble * sin(y / 95 + phase)
    return shared + own
}

/** SplitMix64, as in the iOS app, so the grain is the same on every draw. */
private class SeededRandom(private var state: ULong) {
    fun next(): ULong {
        state += 0x9E37_79B9_7F4A_7C15uL
        var z = state
        z = (z xor (z shr 30)) * 0xBF58_476D_1CE4_E5B9uL
        z = (z xor (z shr 27)) * 0x94D0_49BB_1331_11EBuL
        return z xor (z shr 31)
    }

    /** A value spread evenly from [low] to [high]. */
    fun next(low: Double, high: Double): Double {
        val unit = (next() shr 11).toDouble() / (1uL shl 53).toDouble()
        return low + unit * (high - low)
    }
}

/**
 * A warm glow over the middle of the sunburst that brightens and fades once
 * each time [trigger] goes up. Invisible otherwise.
 */
@Composable
fun CelebrationGlow(trigger: Int, modifier: Modifier = Modifier) {
    val opacity = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        opacity.animateTo(0.8f, tween(300))
        opacity.animateTo(0f, tween(1400))
    }
    Canvas(modifier.fillMaxSize().clearAndSetSemantics {}) {
        val alpha = opacity.value
        if (alpha == 0f) return@Canvas
        drawRect(
            Brush.radialGradient(
                listOf(Color(1f, 0.95f, 0.82f), Color(1f, 0.95f, 0.82f, 0f)),
                center = Offset(size.width / 2, size.height / 2),
                radius = 420.dp.toPx(),
            ),
            alpha = alpha,
        )
    }
}
