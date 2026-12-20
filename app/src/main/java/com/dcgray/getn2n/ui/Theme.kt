package com.dcgray.getn2n.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** In tune: the dark green the iOS app uses. */
val InTune = Color(0xFF1E7A34)
/** Out of tune: a warm red-orange. */
val OutOfTune = Color(0xFFC0461B)

/** A plain light theme for now; the sunburst look comes later. */
@Composable
fun GetN2nTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF8A3B12),
            secondary = Color(0xFFB5651D),
            secondaryContainer = Color(0xFFF6DEC4),
            onSecondaryContainer = Color(0xFF4A2408),
            background = Color(0xFFFFF8F0),
            surface = Color(0xFFFFF8F0),
            surfaceContainer = Color(0xFFFBEBDD),
        ),
        content = content,
    )
}
