package com.dcgray.getn2n.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dcgray.getn2n.tuner.Song
import com.dcgray.getn2n.tuner.songSections
import kotlinx.coroutines.launch

/**
 * The songs in a sheet, grouped by tuning with the current one first, and a
 * search field. Tapping a song hands it to [onSelect] and closes the sheet.
 *
 * @param leftHalf The width of an open foldable's left half, for the sheet to
 *   fill. Null for the usual sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongListSheet(
    songs: List<Song>,
    tuningNames: List<String>,
    currentTuning: String,
    selected: Song?,
    leftHalf: Dp?,
    onSelect: (Song) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // The sheet centers itself in the window: move it from there to the
    // middle of the left half.
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val shift = if (leftHalf != null) (leftHalf - windowWidth) / 2 else 0.dp

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Kept below the status bar from outside. Left to itself, the sheet
        // pads its content by however much of the bar it's under, so a flick
        // to the end of the list pushed it up, made it taller, and set it
        // bouncing without end (Material 3 1.4.0).
        modifier = Modifier.absoluteOffset(x = shift).statusBarsPadding(),
        sheetMaxWidth = leftHalf ?: BottomSheetDefaults.SheetMaxWidth,
        contentWindowInsets = { BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Bottom) },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        // Light status icons, as on the tuner: the sunburst shows above the sheet.
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = false,
            isAppearanceLightNavigationBars = true,
        ),
    ) {
        SongList(songs, tuningNames, currentTuning, selected, onSelect = { song ->
            onSelect(song)
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        })
    }
}

@Composable
private fun SongList(
    songs: List<Song>,
    tuningNames: List<String>,
    currentTuning: String,
    selected: Song?,
    onSelect: (Song) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    // The tuning when the list opened: picking a song changes it, and the
    // sections shouldn't jump while the sheet closes.
    val openedOn = remember { currentTuning }
    val sections = remember(songs, tuningNames, openedOn, search) {
        songSections(songs, tuningNames, openedOn, search)
    }

    Column(Modifier.fillMaxHeight(0.95f).imePadding()) {
        Text(
            "Songs", fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Song or artist") },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
        if (sections.isEmpty()) {
            Text(
                "No songs match “${search.trim()}”", fontSize = 17.sp, color = Secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
            )
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            for (section in sections) {
                item(key = section.tuningName) {
                    Text(
                        section.tuningName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Secondary,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp)
                            .semantics { heading() },
                    )
                }
                items(section.songs, key = { "${it.title}|${it.artist}" }) { song ->
                    SongRow(song, isSelected = song == selected) { onSelect(song) }
                    HorizontalDivider(Modifier.padding(start = 24.dp), color = Secondary.copy(alpha = 0.15f))
                }
            }
        }
    }
}

@Composable
private fun SongRow(song: Song, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = isSelected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(song.title, fontSize = 17.sp, color = Primary)
            Text(song.details, fontSize = 15.sp, color = Secondary)
        }
        if (isSelected) CheckMark()
    }
}

/** Opens the song list. The same glass circle as the help button. */
@Composable
fun SongsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Glass,
        border = BorderStroke(1.dp, GlassEdge),
        modifier = modifier.size(48.dp).semantics {
            contentDescription = "Songs"
            role = Role.Button
        },
    ) {
        Box(contentAlignment = Alignment.Center) { NoteList() }
    }
}

/** [SongLabel]'s text stops growing here. */
internal const val SongLabelMaxFontScale = 1.15f

/** The height of [SongLabel]'s two lines, before font scaling. */
internal val SongLabelTextHeight = 35.dp

/**
 * The song picked from the list, with its capo and other details. One line
 * each, and its text stops growing at a point, so it stays clear of the
 * "All strings in tune" banner below it.
 */
@Composable
fun SongLabel(song: Song, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(SongLabelMaxFontScale)),
    ) {
        Surface(
            shape = CircleShape,
            color = Glass,
            border = BorderStroke(1.dp, GlassEdge),
            modifier = modifier.semantics(mergeDescendants = true) {},
        ) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(song.title, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold,
                     color = Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.details, fontSize = 12.sp, lineHeight = 16.sp,
                     color = Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
