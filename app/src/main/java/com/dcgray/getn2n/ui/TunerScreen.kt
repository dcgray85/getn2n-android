package com.dcgray.getn2n.ui

import android.Manifest
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresPermission
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dcgray.getn2n.tuner.Song
import com.dcgray.getn2n.tuner.TunerUiState
import com.dcgray.getn2n.tuner.TunerUiState.Status
import com.dcgray.getn2n.tuner.TunerViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** The tuner, with its microphone running while the screen is visible. */
@RequiresPermission(Manifest.permission.RECORD_AUDIO)
@Composable
fun TunerRoute(viewModel: TunerViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val song by viewModel.song.collectAsStateWithLifecycle()
    val chimeOn by viewModel.chimeOn.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    var stoppedInBackground by remember { mutableStateOf(false) }

    // The microphone runs only while the app is visible, as on iOS. Back from
    // the background the checks clear; a configuration change keeps them.
    LifecycleStartEffect(Unit) {
        viewModel.start(comingBack = stoppedInBackground)
        onStopOrDispose {
            viewModel.stop()
            stoppedInBackground = activity?.isChangingConfigurations != true
        }
    }

    TunerScreen(
        state, viewModel.tuningNames, viewModel::selectTuning, viewModel::setTwelveString,
        viewModel.songs, song, viewModel::selectSong,
        chimeOn, viewModel::setChimeOn,
    )
}

/** The iOS app's TunerView, for Compose. Draw it over a [SunburstBackground]. */
@Composable
fun TunerScreen(
    state: TunerUiState,
    tuningNames: List<String>,
    onSelectTuning: (String) -> Unit,
    onTwelveString: (Boolean) -> Unit,
    songs: List<Song> = emptyList(),
    song: Song? = null,
    onSelectSong: (Song) -> Unit = {},
    chimeOn: Boolean = true,
    onChime: (Boolean) -> Unit = {},
) {
    var showingSongs by rememberSaveable { mutableStateOf(false) }
    val leftHalf = leftHalfOfFoldable()    // read here, so it's known before the song list opens
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.celebrations) {
        if (state.celebrations > 0) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    Box(Modifier.fillMaxSize()) {
        CelebrationGlow(state.celebrations)
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                // The buttons are the same size, so the picker stays centered.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SongsButton(onClick = { showingSongs = true })
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        TuningPicker(
                            state.tuningName, state.twelveString, tuningNames, onSelectTuning, onTwelveString,
                            chimeOn, onChime,
                        )
                    }
                    HelpButton()
                }
                if (song != null) SongLabel(song, Modifier.align(Alignment.BottomCenter).hangBelow(4.dp))
            }
            // Weighted, so the string row is measured first and always gets its
            // full height: on a short screen the readout gives up the space.
            NoteReadout(state, hasSong = song != null, Modifier.weight(1f).fillMaxWidth())
            StringRow(state)
        }
    }

    if (showingSongs) {
        SongListSheet(
            songs, tuningNames, currentTuning = state.tuningName, selected = song, leftHalf = leftHalf,
            onSelect = onSelectSong, onDismiss = { showingSongs = false },
        )
    }
}

/**
 * Draws just below where it's placed, [gap] down, without taking up any
 * height: the song label's space would shrink or move the dial.
 */
private fun Modifier.hangBelow(gap: Dp) = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(content.width, 0) { content.place(0, gap.roundToPx()) }
}

/**
 * A pill showing the current tuning; tap it for the menu of tunings, with a
 * switch for 12-string guitars below them, and one for the chime.
 */
@Composable
private fun TuningPicker(
    selected: String,
    twelveString: Boolean,
    names: List<String>,
    onSelect: (String) -> Unit,
    onTwelveString: (Boolean) -> Unit,
    chimeOn: Boolean,
    onChime: (Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = Glass,
            border = BorderStroke(1.dp, GlassEdge),
            modifier = Modifier.semantics {
                contentDescription = "Tuning: $selected" + if (twelveString) ", 12-string" else ""
                role = Role.DropdownList
            },
        ) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(selected, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Primary)
                if (twelveString) {
                    Text(
                        "12", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Primary,
                        modifier = Modifier
                            .border(1.5.dp, Primary, CircleShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                UpDownChevrons()
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
                     shape = RoundedCornerShape(16.dp)) {
            for (name in names) {
                DropdownMenuItem(
                    text = { Text(name, fontSize = 17.sp) },
                    leadingIcon = {
                        // Every item keeps the check's space, so the names line up.
                        Box(Modifier.width(18.dp)) { if (name == selected) CheckMark() }
                    },
                    onClick = {
                        onSelect(name)
                        expanded = false
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("12-String", fontSize = 17.sp) },
                leadingIcon = { Box(Modifier.width(18.dp)) { if (twelveString) CheckMark() } },
                onClick = {
                    onTwelveString(!twelveString)
                    expanded = false
                },
                modifier = Modifier.semantics { contentDescription = "12-String, " + if (twelveString) "on" else "off" },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Chime When in Tune", fontSize = 17.sp) },
                leadingIcon = { Box(Modifier.width(18.dp)) { if (chimeOn) CheckMark() } },
                onClick = {
                    onChime(!chimeOn)
                    expanded = false
                },
                modifier = Modifier.semantics {
                    contentDescription = "Chime When in Tune, " + if (chimeOn) "on" else "off"
                },
            )
        }
    }
}

private const val SupportUrl = "https://dcgrayllc.com/support/"

/** The help button's size: the tuning picker's height. */
private val HelpButtonSize = 48.dp

/** Opens the support page in the browser. A glass circle the same height as the tuning picker. */
@Composable
private fun HelpButton() {
    val uriHandler = LocalUriHandler.current
    Surface(
        onClick = {
            // No browser at all is rare; then the tap does nothing.
            try { uriHandler.openUri(SupportUrl) } catch (_: IllegalArgumentException) {}
        },
        shape = CircleShape,
        color = Glass,
        border = BorderStroke(1.dp, GlassEdge),
        modifier = Modifier.size(HelpButtonSize).semantics {
            contentDescription = "Help"
            role = Role.Button
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Primary)
        }
    }
}

/** "All strings in tune", above the note. Always laid out, so showing it doesn't move the note. */
@Composable
private fun AllInTuneBanner(shown: Boolean, modifier: Modifier = Modifier) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(300), label = "banner")
    val scale by animateFloatAsState(
        if (shown) 1f else 0.8f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "banner scale",
    )
    Row(
        modifier.alpha(alpha).scale(scale).then(if (shown) Modifier else Modifier.clearAndSetSemantics {}),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CheckBadge(22.dp)
        Text("All strings in tune", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = InTune)
    }
}

/**
 * The "All strings in tune" banner, the big note name, cents, and the dial,
 * centred in the height it's given. The dial is always shown: with no note it
 * rests at 0 and a status takes the note's place. The note's space is kept
 * either way, so the dial never moves. A faded note (its string has gone
 * quiet) is dimmed, with a prompt to play again, so it doesn't look stuck.
 *
 * On a short screen the gaps close up first, then the note name and the dial
 * shrink together. The smaller text keeps its size, so it stays readable.
 */
@Composable
private fun NoteReadout(state: TunerUiState, hasSong: Boolean, modifier: Modifier = Modifier) {
    val faded = state.status == Status.Faded
    val dim by animateFloatAsState(if (faded) 0.3f else 1f, tween(300), label = "faded")
    val hasNote = state.hasNote
    val color by animateColorAsState(if (state.isInTune) InTune else Primary, tween(200), label = "note colour")
    // Laid out even with no note (as a stand-in A2), to keep its space.
    val noteModifier = Modifier.alpha(if (hasNote) dim else 0f)
        .then(if (hasNote) Modifier else Modifier.clearAndSetSemantics {})

    Layout(
        contents = listOf(
            { AllInTuneBanner(state.allInTune) },
            {
                NoteName(
                    name = if (hasNote) state.noteName else "A",
                    octave = if (hasNote) state.octave else 2,
                    color, noteModifier,
                )
            },
            { Text(centsText(state.cents), fontSize = 20.sp, color = Secondary, modifier = noteModifier) },
            { Box(Modifier.alpha(dim)) { if (!hasNote) Status(state) } },
            {
                Dial(
                    cents = if (hasNote) state.cents else 0.0,
                    inTune = hasNote && state.isInTune,
                    resting = !hasNote,
                    modifier = Modifier.alpha(dim),
                )
            },
            {
                Text(
                    "Play the string again",
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Secondary,
                    modifier = Modifier.alpha(1f - (dim - 0.3f) / 0.7f)
                        .then(if (faded) Modifier else Modifier.clearAndSetSemantics {}),
                )
            },
        ),
        modifier = modifier,
    ) { measurables, constraints ->
        val natural = Constraints(maxWidth = constraints.maxWidth)
        val (banner, name, cents, status) = measurables.take(4).map { it.single().measure(natural) }
        val prompt = measurables[5].single().measure(natural)

        // How far the banner drops when there's a song, to clear its label.
        val songDrop = 14.dp.roundToPx()
        // The song label hangs this far into the readout, and further with larger text.
        val songRoom = 28.dp + SongLabelTextHeight * (fontScale.coerceIn(1f, SongLabelMaxFontScale) - 1f)
        val dialHeight = minOf(constraints.maxWidth, DialMaxWidth.roundToPx()) / 2
        val fit = readoutFit(
            available = constraints.maxHeight,
            fixed = banner.height + cents.height + prompt.height,
            shrinkable = name.height + dialHeight,
            gap = 24.dp.roundToPx(), minGap = 8.dp.roundToPx(),
            songRoom = songRoom.roundToPx(), songDrop = songDrop,
        )
        val dial = measurables[4].single()
            .measure(natural.copy(maxHeight = (dialHeight * fit.scale).roundToInt()))
        val nameHeight = (name.height * fit.scale).roundToInt()
        val gap = fit.gap

        layout(constraints.maxWidth, constraints.maxHeight) {
            fun centre(width: Int) = Alignment.CenterHorizontally.align(width, constraints.maxWidth, layoutDirection)
            // Lower when there's a song, to stay clear of its label, which
            // hangs into this space. Only the banner, so the dial doesn't
            // move. A short screen always keeps room for the label instead.
            val lower = if (hasSong && !fit.cramped) songDrop else 0
            var y = fit.top
            banner.place(centre(banner.width), y + lower)
            y += banner.height + gap
            // Scaled about its centre, so its size changes but not its layout.
            name.placeWithLayer(centre(name.width), y - (name.height - nameHeight) / 2) {
                scaleX = fit.scale
                scaleY = fit.scale
            }
            val headerHeight = nameHeight + gap + cents.height
            cents.place(centre(cents.width), y + nameHeight + gap)
            status.place(centre(status.width), y + (headerHeight - status.height) / 2)
            y += headerHeight + gap
            dial.place(centre(dial.width), y)
            y += dial.height + gap
            prompt.place(centre(prompt.width), y)
        }
    }
}

/**
 * How the readout fits its height: where it starts, the gap between its
 * parts, and the scale of the note name and the dial.
 */
internal data class ReadoutFit(val top: Int, val gap: Int, val scale: Float, val cramped: Boolean)

/**
 * Fits the readout into [available] pixels. At full size it's centred. If
 * that's too tall, or the banner, dropped by [songDrop], would come within
 * [songRoom] of the top and touch the song label, it's cramped: [songRoom] is kept clear at the top, the four
 * gaps close up as far as [minGap], and then the [shrinkable] parts scale down
 * to what the [fixed] ones leave.
 */
internal fun readoutFit(
    available: Int, fixed: Int, shrinkable: Int, gap: Int, minGap: Int, songRoom: Int, songDrop: Int,
): ReadoutFit {
    val spare = available - fixed - shrinkable - 4 * gap
    if (spare >= 0 && spare / 2 + songDrop >= songRoom) return ReadoutFit(top = spare / 2, gap, scale = 1f, cramped = false)

    val room = available - songRoom - fixed
    val crampedGap = ((room - shrinkable) / 4).coerceIn(minGap, gap)
    val scale = ((room - 4 * crampedGap) / shrinkable.toFloat()).coerceIn(0f, 1f)
    return ReadoutFit(top = songRoom, crampedGap, scale, cramped = true)
}

@Composable
private fun NoteName(name: String, octave: Int, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, fontSize = 120.sp, fontWeight = FontWeight.Bold, color = color,
             lineHeight = 120.sp, modifier = Modifier.alignByBaseline())
        Text("$octave", fontSize = 28.sp, color = color.copy(alpha = 0.6f),
             modifier = Modifier.alignByBaseline())
    }
}

/** "+12 cents", "-12 cents", "0 cents": whole cents, never "-0". */
internal fun centsText(cents: Double): String {
    val rounded = cents.roundToInt()
    return if (rounded > 0) "+$rounded cents" else "$rounded cents"
}

/** What's shown in the note's place when there's no note. */
@Composable
private fun Status(state: TunerUiState) {
    when (state.status) {
        Status.Starting -> CircularProgressIndicator(color = Secondary, strokeWidth = 3.dp)
        Status.Failed -> Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Microphone unavailable", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Primary)
            Text(state.failure.orEmpty(), fontSize = 13.sp, color = Secondary, textAlign = TextAlign.Center)
        }
        else -> Text("Play a string", fontSize = 22.sp, color = Secondary)
    }
}

/**
 * The tuning's strings, low to high: the one being heard picked out, and a
 * check on each one that has been held in tune. When they're all done, the
 * chips pop up one after another, low to high.
 *
 * A 12-string's pairs are stacked, the thinner string on top. Strings tuned
 * to the same note can't be told apart, so all of them are picked out when
 * that note is heard.
 */
@Composable
private fun StringRow(state: TunerUiState) {
    val raised = remember { mutableStateListOf<Int>() }
    LaunchedEffect(state.celebrations) {
        if (state.celebrations == 0) return@LaunchedEffect
        for (index in state.stringNames.indices) {
            raised += index
            delay(90)
        }
        delay(200)
        raised.clear()
    }

    // Corners that follow the chips' curve: a capsule's round ends would
    // crowd the corner chips of a 12-string's two rows.
    val shape = RoundedCornerShape(26.dp)
    val courses = state.stringNames.indices.chunked(state.stringsPerCourse.coerceAtLeast(1))
    Row(
        Modifier
            .background(Glass, shape)
            .border(1.dp, GlassEdge, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (course in courses) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (index in course.reversed()) {
                    StringChip(
                        name = state.stringNames[index],
                        heard = state.hasNote && index in state.heardStrings,
                        inTune = state.isInTune,
                        tuned = index in state.tunedStrings,
                        raised = index in raised,
                    )
                }
            }
        }
    }
}

@Composable
private fun StringChip(name: String, heard: Boolean, inTune: Boolean, tuned: Boolean, raised: Boolean) {
    val fill by animateColorAsState(
        when {
            heard && inTune -> InTune
            heard -> OutOfTune
            else -> Color.Transparent
        }, tween(200), label = "chip fill",
    )
    val ring by animateColorAsState(if (tuned && !heard) InTune else Color.Transparent, tween(300), label = "ring")
    val text by animateColorAsState(
        when {
            heard -> Color.White
            tuned -> InTune
            else -> Primary
        }, tween(200), label = "chip text",
    )
    val scale by animateFloatAsState(
        if (raised) 1.25f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "raised",
    )

    Box(
        Modifier
            .scale(scale)
            .size(40.dp)
            .clearAndSetSemantics {
                contentDescription = name + (if (tuned) ", in tune" else "") + (if (heard) ", playing" else "")
            },
    ) {
        Box(
            Modifier.matchParentSize().background(fill, CircleShape).border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = text)
        }
        AnimatedVisibility(
            tuned,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp),
        ) {
            CheckBadge(15.dp)
        }
    }
}

@Preview(widthDp = 400, heightDp = 860)
@Composable
private fun TunerScreenPreview() {
    GetN2nTheme {
        SunburstBackground()
        TunerScreen(
            TunerUiState(
                tuningName = "Standard", stringNames = listOf("E", "A", "D", "G", "B", "E"),
                status = Status.Hearing, noteName = "D", octave = 3, cents = -18.0,
                heardStrings = setOf(2), tunedStrings = setOf(0, 1),
            ),
            tuningNames = listOf("Standard", "Drop D"),
            onSelectTuning = {},
            onTwelveString = {},
        )
    }
}

@Preview(widthDp = 400, heightDp = 860)
@Composable
private fun TwelveStringPreview() {
    GetN2nTheme {
        SunburstBackground()
        TunerScreen(
            TunerUiState(
                tuningName = "Standard", twelveString = true,
                stringNames = listOf("E", "E", "A", "A", "D", "D", "G", "G", "B", "B", "E", "E"),
                status = Status.Hearing, noteName = "B", octave = 3, cents = 1.0, isInTune = true,
                heardStrings = setOf(8, 9), tunedStrings = setOf(0, 1, 8),
            ),
            tuningNames = listOf("Standard", "Drop D"),
            onSelectTuning = {},
            onTwelveString = {},
        )
    }
}
