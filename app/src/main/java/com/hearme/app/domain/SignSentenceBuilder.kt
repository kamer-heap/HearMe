package com.hearme.app.domain

/**
 * Joins recognised signs into a readable sentence (Sign mode step 8).
 *
 * Duplicate prevention: the same word is NOT added twice in a row while the signer keeps holding
 * the sign. It can be repeated after the hand leaves the camera view (or shows no sign), or after
 * [repeatGapMs].
 */
class SignSentenceBuilder(private val repeatGapMs: Long = 3_000) {
    private val words = mutableListOf<String>()
    private var lastAddedAt = 0L
    private var resetSinceLast = true

    val wordList: List<String> get() = words.toList()

    /** Offers a stable recognised word. Returns true if it was added. */
    fun offer(word: String, now: Long): Boolean {
        val w = word.trim()
        if (w.isEmpty()) return false
        val last = words.lastOrNull()
        val same = last != null && last.equals(w, ignoreCase = true)
        if (same && !resetSinceLast && now - lastAddedAt < repeatGapMs) return false
        words += w
        lastAddedAt = now
        resetSinceLast = false
        return true
    }

    /** Hand left the view or "no sign": the next identical sign counts as a new word. */
    fun gap() { resetSinceLast = true }

    fun undo() { if (words.isNotEmpty()) words.removeAt(words.size - 1) }

    fun clear() { words.clear(); resetSinceLast = true }

    /** "hello" "thank you" -> "Hello thank you" */
    fun text(): String {
        if (words.isEmpty()) return ""
        val joined = words.joinToString(" ") { it.lowercase() }
        return joined.replaceFirstChar { it.uppercase() }
    }
}
