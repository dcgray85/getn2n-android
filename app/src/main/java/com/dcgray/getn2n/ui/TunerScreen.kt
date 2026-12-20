package com.dcgray.getn2n.ui

import android.Manifest
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresPermission
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dcgray.getn2n.tuner.TunerUiState
import com.dcgray.getn2n.tuner.TunerUiState.Status
import com.dcgray.getn2n.tuner.TunerViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

/** The tuner, with its microphone running while the screen is visible. */
@RequiresPermission(Manifest.permission.RECORD_AUDIO)
@Composable
fun TunerRoute(viewModel: TunerViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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

    TunerScreen(state, viewModel.tuningNames, viewModel::selectTuning)
}

@Composable
fun TunerScreen(
    state: TunerUiState,
    tuningNames: List<String>,
    onSelectTuning: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.celebrations) {
        if (state.celebrations > 0) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TuningPicker(state.tuningName, tuningNames, onSelectTuning)
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(state.allInTune) {
            Text("✓ All strings in tune", color = InTune, fontWeight = FontWeight.SemiBold,
                 style = MaterialTheme.typography.titleMedium)
        }
        Readout(state)
        Spacer(Modifier.height(24.dp))
        CentsMeter(cents = if (state.hasNote) state.cents else 0.0,
                   inTune = state.isInTune, active = state.status == Status.Hearing)
        Spacer(Modifier.weight(1f))
        StringRow(state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TuningPicker(selected: String, names: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("Tuning") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (name in names) {
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    onSelect(name)
                    expanded = false
                })
            }
        }
    }
}

/** The note and how far off it is, or what's going on when there's no note. */
@Composable
private fun Readout(state: TunerUiState) {
    Box(Modifier.height(160.dp), contentAlignment = Alignment.Center) {
        when {
            state.status == Status.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Microphone unavailable", style = MaterialTheme.typography.titleMedium)
                Text(state.failure.orEmpty(), style = MaterialTheme.typography.bodySmall)
            }
            state.hasNote -> Column(
                Modifier.alpha(if (state.status == Status.Faded) 0.45f else 1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(state.noteName, fontSize = 96.sp, fontWeight = FontWeight.Bold,
                         color = if (state.isInTune) InTune else MaterialTheme.colorScheme.onBackground)
                    Text("${state.octave}", fontSize = 28.sp, modifier = Modifier.padding(bottom = 20.dp))
                }
                Text(centsText(state.cents, state.isInTune),
                     color = if (state.isInTune) InTune else OutOfTune,
                     style = MaterialTheme.typography.titleMedium)
            }
            state.status == Status.Starting -> Text("Starting the microphone…")
            else -> Text("Play a string", style = MaterialTheme.typography.headlineSmall,
                         color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        }
    }
}

private fun centsText(cents: Double, inTune: Boolean): String {
    val rounded = cents.roundToInt()
    return when {
        inTune -> "In tune"
        rounded > 0 -> "$rounded cents sharp"
        else -> "${abs(rounded)} cents flat"
    }
}

/** -50 to +50 cents, the in-tune band (±2) in green, and a needle. */
@Composable
private fun CentsMeter(cents: Double, inTune: Boolean, active: Boolean) {
    val position by animateFloatAsState((cents.coerceIn(-50.0, 50.0) / 50.0).toFloat(), label = "needle")
    val needleColor = when {
        !active -> Color.Gray
        inTune -> InTune
        else -> OutOfTune
    }
    Canvas(
        Modifier.fillMaxWidth().height(48.dp)
            .semantics { contentDescription = "Tuning meter" }
    ) {
        val mid = size.width / 2
        val y = size.height / 2
        drawLine(Color.LightGray, Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        val band = size.width / 2 * (2f / 50f)
        drawLine(InTune.copy(alpha = 0.35f), Offset(mid - band, y), Offset(mid + band, y), strokeWidth = 12.dp.toPx())
        for (tick in -5..5) {
            val x = mid + tick * size.width / 10 * 0.98f
            val h = if (tick == 0) size.height * 0.45f else size.height * 0.2f
            drawLine(Color.Gray, Offset(x, y - h), Offset(x, y + h), strokeWidth = 1.5.dp.toPx())
        }
        val x = mid + position * size.width / 2 * 0.98f
        drawLine(needleColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
    }
}

/** The tuning's strings, low to high: the one being heard picked out, and a check on each tuned one. */
@Composable
private fun StringRow(state: TunerUiState) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        state.stringNames.forEachIndexed { index, name ->
            val heard = index == state.heardString && state.hasNote
            val tuned = index in state.tunedStrings
            Box(contentAlignment = Alignment.TopEnd) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        heard && state.isInTune -> InTune
                        heard -> OutOfTune
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    border = if (tuned && !heard) BorderStroke(2.dp, InTune) else null,
                    modifier = Modifier.size(44.dp).semantics {
                        contentDescription = name + (if (tuned) ", in tune" else "") + (if (heard) ", playing" else "")
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(name, fontWeight = FontWeight.SemiBold,
                             color = if (heard) Color.White else MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                if (tuned) Text("✓", color = InTune, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TunerScreenPreview() {
    GetN2nTheme {
        TunerScreen(
            TunerUiState(
                tuningName = "Standard", stringNames = listOf("E", "A", "D", "G", "B", "E"),
                status = Status.Hearing, noteName = "D", octave = 3, cents = -12.0,
                heardString = 2, tunedStrings = setOf(0, 1),
            ),
            tuningNames = listOf("Standard", "Drop D"),
            onSelectTuning = {},
        )
    }
}
