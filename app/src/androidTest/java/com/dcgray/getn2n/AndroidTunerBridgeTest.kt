package com.dcgray.getn2n

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dcgray.getn2n.tuner.Song
import com.dcgray.getn2n.tuner.songSections
import com.dcgray.tunerkit.AndroidTuner
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.swift.swiftkit.core.SwiftArena
import kotlin.math.abs

/** Calls TunerKit's Swift tuner through JNI on the device, as the app does. */
@RunWith(AndroidJUnit4::class)
class AndroidTunerBridgeTest {

    @Test fun listsTuningsWithTheirFlats() {
        val names = AndroidTuner.tuningNames()
        assertEquals("Standard", names.first())
        assertEquals(8, names.size)
        assertArrayEquals(arrayOf("Eb", "Ab", "Db", "Gb", "Bb", "Eb"), AndroidTuner.stringNames("Half Step Down", false))
    }

    @Test fun listsSongsWithTheirDetails() {
        val songs = Song.all()
        val tunings = AndroidTuner.tuningNames().toList()

        assertEquals(AndroidTuner.songCount(), songs.size)
        assertEquals("Eagles · Capo 7 · 12-string on the recording", songs.first { it.title == "Hotel California" }.details)
        assertEquals("Drop D", songs.first { it.title == "Everlong" }.tuningName)
        // Every song's tuning is one the picker offers, so none is left out of the list.
        assertEquals(songs.toSet(), songSections(songs, tunings, "Standard").flatMap { it.songs }.toSet())
    }

    @Test fun hearsASharpGThenChecksItWhenTuned() {
        SwiftArena.ofConfined().use { arena ->
            val tuner = AndroidTuner.init(SAMPLE_RATE, "Standard", false, arena)
            val g3 = 195.9977

            for (chunk in chunks(pluck(detune(g3, 8.0)))) tuner.process(chunk)
            assertEquals(1, tuner.stateKind)
            assertEquals("G", tuner.noteName)
            assertEquals(3, tuner.octave)
            assertEquals(1 shl 3, tuner.heardMask)
            assertTrue("cents ${tuner.cents}", abs(tuner.cents - 8) < 1)
            assertFalse(tuner.isInTune)

            for (chunk in chunks(pluck(g3))) tuner.process(chunk)
            assertTrue(tuner.isInTune)
            assertEquals(1 shl 3, tuner.tunedMask)
        }
    }
}
