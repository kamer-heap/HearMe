package com.hearme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignSentenceBuilderTest {
    @Test fun joinsWords() {
        val b = SignSentenceBuilder()
        b.offer("hello", 0); b.offer("Thank you", 100)
        assertEquals("Hello thank you", b.text())
    }

    @Test fun holdingTheSameSignAddsItOnce() {
        val b = SignSentenceBuilder()
        assertTrue(b.offer("Help", 0))
        assertFalse(b.offer("Help", 500))
        assertFalse(b.offer("Help", 1000))
        assertEquals("Help", b.text())
    }

    @Test fun sameSignAgainAfterHandLeft() {
        val b = SignSentenceBuilder()
        b.offer("Yes", 0); b.gap()
        assertTrue(b.offer("Yes", 400))
        assertEquals("Yes yes", b.text())
    }

    @Test fun undoAndClear() {
        val b = SignSentenceBuilder()
        b.offer("Please", 0); b.offer("help", 10)
        b.undo()
        assertEquals("Please", b.text())
        b.clear()
        assertEquals("", b.text())
    }
}
