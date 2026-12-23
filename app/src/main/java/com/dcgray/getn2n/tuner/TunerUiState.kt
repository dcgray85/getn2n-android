package com.dcgray.getn2n.tuner

/** Everything the tuner screen shows: a snapshot of the Swift tuner after each chunk. */
data class TunerUiState(
    val tuningName: String,
    /** On a 12-string guitar. */
    val twelveString: Boolean = false,
    /**
     * The tuning's strings, low to high, with its sharps or flats. On a
     * 12-string, each pair together, its thicker string first.
     */
    val stringNames: List<String> = emptyList(),
    /** Strings in each pair (course): 1 on a six-string, 2 on a 12-string. */
    val stringsPerCourse: Int = if (twelveString) 2 else 1,
    val status: Status = Status.Starting,
    /** The note heard ("" when none), e.g. "Eb", and its octave. */
    val noteName: String = "",
    val octave: Int = 0,
    /** Smoothed cents off the note: + sharp, - flat. */
    val cents: Double = 0.0,
    val isInTune: Boolean = false,
    /**
     * Indices into [stringNames] of the string being heard. Strings tuned to
     * the same note (a 12-string's unison pairs) can't be told apart, so
     * all of them.
     */
    val heardStrings: Set<Int> = emptySet(),
    /** Indices into [stringNames] that have been held in tune. */
    val tunedStrings: Set<Int> = emptySet(),
    val allInTune: Boolean = false,
    /** Goes up by one each time every string comes into tune. */
    val celebrations: Int = 0,
    /** Why the microphone couldn't start, when [status] is [Status.Failed]. */
    val failure: String? = null,
) {
    enum class Status {
        /** The microphone is starting. */
        Starting,
        /** Running, nothing heard yet. */
        Listening,
        /** Showing the note being played. */
        Hearing,
        /** Showing the last note; its string has gone quiet. */
        Faded,
        /** The microphone couldn't start. */
        Failed,
    }

    /** A note is on screen, live or faded. */
    val hasNote: Boolean get() = status == Status.Hearing || status == Status.Faded

    companion object {
        /** AndroidTuner.stateKind: 0 listening, 1 hearing, 2 faded. */
        fun status(stateKind: Int): Status = when (stateKind) {
            1 -> Status.Hearing
            2 -> Status.Faded
            else -> Status.Listening
        }

        /** AndroidTuner.tunedMask and heardMask: bit n is string n. */
        fun strings(mask: Int, stringCount: Int): Set<Int> =
            (0 until stringCount).filterTo(mutableSetOf()) { mask and (1 shl it) != 0 }
    }
}
