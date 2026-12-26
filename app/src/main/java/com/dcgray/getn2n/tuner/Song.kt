package com.dcgray.getn2n.tuner

import com.dcgray.tunerkit.AndroidTuner
import java.text.Normalizer
import java.util.Locale

/** A well-known song and the tuning its studio recording uses, from TunerKit's `Song.all`. */
data class Song(
    val title: String,
    val artist: String,
    /** One of the tuning picker's names. */
    val tuningName: String,
    /** The fret the capo goes on after tuning; 0 when there's none, or it isn't known. */
    val capo: Int = 0,
    /** The recording features a 12-string guitar. */
    val twelveString: Boolean = false,
    /** Anything else worth knowing ("" when nothing). */
    val note: String = "",
) {
    /**
     * The artist, then what to know before playing along:
     * "Eagles · Capo 7 · 12-string on the recording".
     */
    val details: String
        get() = listOfNotNull(
            artist,
            "Capo $capo".takeIf { capo > 0 },
            "12-string on the recording".takeIf { twelveString },
            note.takeIf { it.isNotEmpty() },
        ).joinToString(" · ")

    /**
     * Every word of [search] is somewhere in the title or artist, in any
     * order: "nirvana lith" finds Lithium. An empty search matches.
     */
    fun matches(search: String): Boolean {
        val text = searchable("$title $artist")
        return searchable(search).split(whitespace).all { it in text }
    }

    companion object {
        /** Every song in TunerKit's list. */
        fun all(): List<Song> = (0 until AndroidTuner.songCount()).map { i ->
            Song(
                title = AndroidTuner.songTitle(i),
                artist = AndroidTuner.songArtist(i),
                tuningName = AndroidTuner.songTuningName(i),
                capo = AndroidTuner.songCapo(i),
                twelveString = AndroidTuner.songIsTwelveString(i),
                note = AndroidTuner.songNote(i),
            )
        }

        private val whitespace = Regex("\\s+")

        /** Combining accents, once split from their letters, and every kind of apostrophe. */
        private val ignored = Regex("[\\p{Mn}'’‘ʼ`]")

        /** [text] without what people type differently: capitals, accents and apostrophes. */
        private fun searchable(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD).replace(ignored, "").lowercase(Locale.ROOT).trim()
    }
}

/** The songs in one tuning, as a section of the song list. */
data class SongSection(val tuningName: String, val songs: List<Song>)

/**
 * The songs that match [search], grouped by tuning: [current] first (what can
 * be played without retuning), then the order of [tuningNames]. Tunings with
 * no matching songs are left out.
 */
fun songSections(
    songs: List<Song>,
    tuningNames: List<String>,
    current: String,
    search: String = "",
): List<SongSection> {
    val found = songs.filter { it.matches(search) }.groupBy { it.tuningName }
    return tuningNames.sortedByDescending { it == current }
        .mapNotNull { name -> found[name]?.let { SongSection(name, it) } }
}
