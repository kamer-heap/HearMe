package com.hearme.app.domain

import com.hearme.app.data.SoundProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PriorityEngineTest {
    private var now = 0L
    private val engine = PriorityEngine(now = { now })
    private val doorbell = SoundProfile(
        id = 1, builtinKey = "doorbell",
        severities = mapOf(Mode.HOME to Severity.HIGH, Mode.ROAD to Severity.OFF),
    )

    private fun frame(score: Float, mode: Mode = Mode.HOME) =
        engine.evaluate(mapOf(1L to score), listOf(doorbell), mode).also { now += 500 }

    @Test fun needsTwoOfThreeWindows() {
        assertTrue(frame(0.9f).isEmpty())
        assertEquals(1, frame(0.9f).size)
    }

    @Test fun cooldownBlocksRepeats() {
        frame(0.9f); frame(0.9f)          // alert
        repeat(10) { assertTrue(frame(0.9f).isEmpty()) } // within 30 s
        now += 30_000
        assertEquals(1, frame(0.9f).size) // hits kept building up; alerts as soon as cooldown ends
    }

    @Test fun offInModeNeverAlerts() {
        repeat(5) { assertTrue(frame(0.9f, Mode.ROAD).isEmpty()) }
    }

    @Test fun mutedSoundIsSilent() {
        val muted = doorbell.copy(muteUntil = 10_000_000)
        repeat(4) { assertTrue(engine.evaluate(mapOf(1L to 0.9f), listOf(muted), Mode.HOME).isEmpty()) }
    }

    @Test fun lowScoreIsMarkedPossible() {
        val t = PriorityEngine.thresholdFor(doorbell)
        frame(t + 0.01f)
        val d = frame(t + 0.01f).single()
        assertTrue(d.possible)
    }
}
