package com.dcgray.getn2n.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The iOS app's colours, so the two apps look the same.

/** In tune: a deep green that reads on the light maple middle of the sunburst. */
val InTune = Color(0xFF00541F)

/** The needle when out of tune: the dark oxblood of the sunburst's rim. */
val OutOfTune = Color(0xFF3D0A08)

/** Main text: black, as on iOS. */
val Primary = Color.Black

/** Secondary text and marks: iOS's secondary label colour. */
val Secondary = Color(0x993C3C43)

/**
 * The "glass" behind the tuning picker and the string row: a warm, mostly
 * opaque peach, matched to how iOS's Liquid Glass looks over the sunburst
 * (it brightens what's behind it, which plain translucent white can't).
 */
val Glass = Color(1f, 0.70f, 0.57f, 0.78f)
val GlassEdge = Color.White.copy(alpha = 0.45f)

/** Light, for the sunburst; text is black on it, as on iOS. */
@Composable
fun GetN2nTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = OutOfTune,
            onPrimary = Color.White,
            secondary = Color(0xFFB5651D),
            background = Color(0xFFF0C48C),
            onBackground = Primary,
            surface = Color(0xFFFFF3E6),
            onSurface = Primary,
            surfaceContainer = Color(0xFFFFF3E6),
        ),
        content = content,
    )
}
