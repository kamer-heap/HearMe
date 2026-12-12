package com.hearme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses the real BuiltInSounds groups. Scores are invented but shaped like YAMNet output. */
class SoundDetectorTest {
    private fun run(d: SoundDetector, frame: Map<String, Float>, times: Int = 3): SoundDetector.Result {
        var r: SoundDetector.Result? = null
        repeat(times) { r = d.process(frame) }
        return r!!
    }

    @Test fun fireAlarmWithBabyCrySideScoreIsFireAlarm() {
        // The reported bug: a smoke alarm where "Baby cry" also gets a score.
        val frame = mapOf("Smoke detector, smoke alarm" to 0.35f, "Beep, bleep" to 0.30f, "Baby cry, infant cry" to 0.40f, "Music" to 0.05f)
        val r = run(SoundDetector(), frame)
        assertEquals("fire_alarm", r.winner) // safety bias: 0.35 >= 0.6 x 0.40
    }

    @Test fun clearBabyCryIsBabyCry() {
        val frame = mapOf("Baby cry, infant cry" to 0.7f, "Crying, sobbing" to 0.3f, "Speech" to 0.1f, "Alarm" to 0.02f)
        assertEquals("baby_cry", run(SoundDetector(), frame).winner)
    }

    @Test fun doorbellBeatsPhoneWhenClear() {
        val frame = mapOf("Doorbell" to 0.6f, "Ding-dong" to 0.4f, "Telephone bell ringing" to 0.1f)
        assertEquals("doorbell", run(SoundDetector(), frame).winner)
    }

    @Test fun closeNonSafetySoundsAreAmbiguous() {
        val frame = mapOf("Doorbell" to 0.40f, "Telephone bell ringing" to 0.38f)
        val r = run(SoundDetector(), frame)
        assertNull(r.winner)
        assertTrue(r.ambiguous)
    }

    @Test fun oneWindowIsNotEnough() {
        val d = SoundDetector()
        val r = d.process(mapOf("Siren" to 0.9f))
        assertNull(r.winner) // needs 2 of 3 windows in the top labels
    }

    @Test fun silenceNeverWins() {
        val frame = mapOf("Silence" to 0.9f, "Alarm" to 0.2f)
        assertNull(run(SoundDetector(), frame).winner)
    }

    @Test fun weakSideScoreOutsideTopFiveIsIgnored() {
        val frame = mapOf(
            "Speech" to 0.9f, "Music" to 0.8f, "Inside, small room" to 0.7f, "Narration, monologue" to 0.6f,
            "Conversation" to 0.5f, "Car alarm" to 0.2f,
        )
        assertNull(run(SoundDetector(), frame).winner)
    }
}
