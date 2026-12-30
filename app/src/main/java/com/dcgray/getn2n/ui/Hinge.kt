package com.dcgray.getn2n.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.emptyFlow

/**
 * The width of the screen's left half on an open foldable, or null where the
 * song list should be the usual sheet: a regular phone or tablet, a foldable's
 * cover screen, or a flip phone.
 *
 * - Opened like a book, the left half ends at the hinge.
 * - Turned sideways and flat, the hinge runs across, so it's half the window.
 *   Half open that way, the phone stands like a laptop and gets the usual sheet.
 */
@Composable
fun leftHalfOfFoldable(): Dp? {
    val activity = LocalActivity.current    // null in previews
    val layoutInfo by remember(activity) {
        activity?.let { WindowInfoTracker.getOrCreate(it).windowLayoutInfo(it) } ?: emptyFlow()
    }.collectAsStateWithLifecycle(initialValue = null)
    val windowWidth = LocalWindowInfo.current.containerSize.width

    val hinge = layoutInfo?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull() ?: return null
    return with(LocalDensity.current) {
        when {
            // A flip phone's hinge runs across a narrow window.
            windowWidth.toDp() < 600.dp -> null
            hinge.orientation == FoldingFeature.Orientation.VERTICAL -> hinge.bounds.left.toDp().takeIf { it > 0.dp }
            hinge.state == FoldingFeature.State.FLAT -> windowWidth.toDp() / 2
            else -> null
        }
    }
}
