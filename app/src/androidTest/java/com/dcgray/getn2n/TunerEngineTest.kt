package com.dcgray.getn2n

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dcgray.getn2n.audio.AudioInputException
import com.dcgray.getn2n.tuner.TunerEngine
import com.dcgray.getn2n.tuner.TunerUiState
import com.dcgray.getn2n.tuner.TunerUiState.Status
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The engine end to end on the device: synthetic audio in, UI state out, through the Swift tuner. */
@RunWith(AndroidJUnit4::class)
class TunerEngineTest {

    private val a2 = 110.0
    private val d3 = 146.8324

    private fun TunerEngine.awaitState(predicate: (TunerUiState) -> Boolean) = runBlocking {
        withTimeout(10_000) { state.first(predicate) }
    }

    @Test fun showsTheNoteAndChecksTheString() {
        val input = SyntheticInput(listOf(pluck(detune(a2, -20.0)), pluck(a2)))
        TunerEngine("Standard", twelveString = false) { input }.use { engine ->
            runBlocking {
                val job = launch { engine.run() }
                val flat = engine.awaitState { it.status == Status.Hearing && it.cents < -15 }
                assertEquals("A", flat.noteName)
                assertEquals(setOf(1), flat.heardStrings)
                val tuned = engine.awaitState { 1 in it.tunedStrings }
                assertTrue(tuned.isInTune)
                job.cancel()
                job.join()
            }
            assertTrue("the input is closed when the run ends", input.closed)
        }
    }

    @Test fun keepsChecksAcrossRunsUntilStartOverOrATuningChange() {
        TunerEngine("Standard", twelveString = false) { SyntheticInput(listOf(pluck(d3))) }.use { engine ->
            runBlocking {
                var job = launch { engine.run() }
                engine.awaitState { 2 in it.tunedStrings }
                job.cancel(); job.join()

                job = launch { engine.run() }   // paused and resumed: checks kept
                engine.awaitState { it.status != Status.Starting }
                assertTrue(2 in engine.state.value.tunedStrings)

                engine.startOver()
                engine.awaitState { it.tunedStrings.isEmpty() }
                engine.awaitState { 2 in it.tunedStrings }   // the string plays again

                engine.setTuning("DADGAD", twelveString = false)
                val dadgad = engine.awaitState { it.tuningName == "DADGAD" && it.stringNames.size == 6 }
                assertEquals(listOf("D", "A", "D", "G", "A", "D"), dadgad.stringNames)
                job.cancel(); job.join()
            }
        }
    }

    @Test fun switchesToTwelveStringsAndHearsAUnisonPairAsBoth() {
        val b3 = 246.9417
        TunerEngine("Standard", twelveString = false) { SyntheticInput(listOf(pluck(b3))) }.use { engine ->
            runBlocking {
                engine.setTuning("Standard", twelveString = true)   // before any audio
                val job = launch { engine.run() }
                val pair = engine.awaitState { it.stringNames.size == 12 && 8 in it.tunedStrings }
                assertTrue(pair.twelveString)
                assertEquals(2, pair.stringsPerCourse)
                assertEquals(setOf(8, 9), pair.heardStrings)
                assertEquals("one pluck checks one string of the pair", setOf(8), pair.tunedStrings)
                job.cancel(); job.join()
            }
        }
    }

    @Test fun aCheckCuesOnceAndIgnoresTheMicrophoneMeanwhile() {
        val cues = java.util.concurrent.CopyOnWriteArrayList<String>()
        val input = SyntheticInput(listOf(pluck(a2), pluck(d3)))
        TunerEngine("Standard", twelveString = false, onCheck = { cues += it; 60_000 }) { input }.use { engine ->
            runBlocking {
                val job = launch(kotlinx.coroutines.Dispatchers.Default) { engine.run() }
                engine.awaitState { 1 in it.tunedStrings }
                kotlinx.coroutines.delay(1_500)      // the D plays, unheard
                job.cancel(); job.join()
            }
            assertEquals(listOf("A on the fifth string is now in tune."), cues)
            assertEquals("A", engine.state.value.noteName)
            assertEquals(setOf(1), engine.state.value.tunedStrings)
        }
    }

    @Test fun showsWhyTheMicrophoneCouldNotStart() {
        TunerEngine("Standard", twelveString = false) { throw AudioInputException("No microphone input is available.") }.use { engine ->
            runBlocking { engine.run() }
            assertEquals(Status.Failed, engine.state.value.status)
            assertEquals("No microphone input is available.", engine.state.value.failure)
            assertEquals("the string row still shows", 6, engine.state.value.stringNames.size)
        }
    }
}
