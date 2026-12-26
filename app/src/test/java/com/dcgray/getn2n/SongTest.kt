package com.dcgray.getn2n

import com.dcgray.getn2n.tuner.Song
import com.dcgray.getn2n.tuner.SongSection
import com.dcgray.getn2n.tuner.songSections
import org.junit.Assert.assertEquals
import org.junit.Test

/** The song list's grouping, search and details, as in the iOS app's SongSectionTests. */
class SongTest {

    private val lithium = Song("Lithium", "Nirvana", "Whole Step Down")
    private val sweetChild = Song("Sweet Child O' Mine", "Guns N' Roses", "Half Step Down")
    private val bothSides = Song("Both Sides, Now", "Joni Mitchell", "Open D", capo = 4)
    private val everlong = Song("Everlong", "Foo Fighters", "Drop D")
    private val deja = Song("Déjà Vu", "Someone", "Drop D")
    private val songs = listOf(lithium, sweetChild, bothSides, everlong, deja)
    private val tunings = listOf("Standard", "Drop D", "Half Step Down", "Whole Step Down", "Open D")

    private fun found(search: String) = songs.filter { it.matches(search) }

    @Test fun currentTuningComesFirst() {
        val sections = songSections(songs, tunings, current = "Open D")

        assertEquals(listOf("Open D", "Drop D", "Half Step Down", "Whole Step Down"), sections.map { it.tuningName })
        assertEquals(listOf(everlong, deja), sections[1].songs)
    }

    @Test fun currentTuningWithNoSongsIsLeftOut() {
        assertEquals(
            listOf("Drop D", "Half Step Down", "Whole Step Down", "Open D"),
            songSections(songs, tunings, current = "Standard").map { it.tuningName },
        )
    }

    @Test fun searchKeepsOnlyTuningsWithAMatch() {
        assertEquals(
            listOf(SongSection("Whole Step Down", listOf(lithium))),
            songSections(songs, tunings, "Drop D", "lithium"),
        )
        assertEquals(emptyList<SongSection>(), songSections(songs, tunings, "Drop D", "zzz"))
    }

    @Test fun findsByTitleOrArtistInAnyOrder() {
        for (search in listOf("lith", "NIRVANA", "nirvana lith", " lithium ")) {
            assertEquals(search, listOf(lithium), found(search))
        }
        assertEquals(emptyList<Song>(), found("nirvana everlong"))
    }

    @Test fun apostrophesCanBeStraightCurlyOrLeftOut() {
        for (search in listOf("o' mine", "O’ Mine", "o mine", "guns n’ roses", "guns n roses")) {
            assertEquals(search, listOf(sweetChild), found(search))
        }
    }

    @Test fun accentsAndPunctuationCanBeLeftOut() {
        assertEquals(listOf(deja), found("deja vu"))
        assertEquals(listOf(bothSides), found("both sides now"))
    }

    @Test fun emptySearchFindsEverything() {
        assertEquals(songs, found(""))
        assertEquals(songs, found("  "))
    }

    @Test fun detailsListOnlyWhatApplies() {
        assertEquals("Foo Fighters", everlong.details)
        assertEquals("Joni Mitchell · Capo 4", bothSides.details)
        assertEquals(
            "A · Capo 7 · 12-string on the recording · Live",
            Song("T", "A", "Standard", capo = 7, twelveString = true, note = "Live").details,
        )
    }
}
