package com.hearme.app.domain

/**
 * Turns YAMNet's 521 per-window label scores into ONE decision about which built-in sound
 * (if any) is happening. Pure Kotlin, unit-tested.
 *
 * Why this exists (root cause of "fire alarm classified as baby crying"):
 * YAMNet is a multi-label model - each of its 521 scores is an independent sigmoid, so for an
 * electronic alarm several unrelated classes (Alarm, Beep, Siren, Whistle, Baby cry...) can all
 * be raised at the same time. The old code checked each sound against its own threshold and
 * alerted for EVERY sound that passed, so a fire alarm whose "Baby cry" score happened to pass
 * produced a baby-crying alert. It also shared "Beep, bleep" between alarm clock and nothing
 * else, so smoke-alarm beeps counted against the fire alarm.
 *
 * Now:
 *  1. group score   = max(label weight x label score) over the sound's own labels (exclusive).
 *  2. smoothing     = mean of the last [window] windows (about 1.5 s).
 *  3. top-k check   = one of the sound's labels must be in YAMNet's top [topK] labels in at
 *                     least [topHitsNeeded] of the last [window] windows (rejects weak side-scores).
 *  4. winner-take-all: only the best-scoring sound can alert; if the runner-up is within
 *                     [margin], the result is ambiguous and nothing alerts...
 *  5. ...unless one of the two is safety-critical (fire alarm, siren): then the safety sound wins
 *                     ("safety bias", documented in README). A safety sound that is close behind
 *                     a non-safety winner also takes over.
 * Thresholds per sensitivity are applied later by PriorityEngine.
 */
class SoundDetector(
    private val sounds: List<BuiltInSound> = BuiltInSounds.all,
    private val window: Int = 3,
    private val topK: Int = 5,
    private val topHitsNeeded: Int = 2,
    private val margin: Float = 1.2f,
    private val safetyRatio: Float = 0.6f,
    /** Below this a sound is not even a candidate (removes noise wins). */
    private val minEvidence: Float = 0.08f,
) {
    data class Result(
        /** Smoothed score per sound key (all sounds, for diagnostics). */
        val smoothed: Map<String, Float>,
        /** Sound key that won this window, or null. */
        val winner: String?,
        /** True when two non-safety sounds were too close to call. */
        val ambiguous: Boolean,
        /** YAMNet top labels of this window, best first. */
        val top: List<Pair<String, Float>>,
    ) {
        val winnerScore: Float get() = winner?.let { smoothed[it] } ?: 0f
    }

    private val raw = HashMap<String, ArrayDeque<Float>>()
    private val inTop = HashMap<String, ArrayDeque<Boolean>>()

    fun reset() {
        raw.clear()
        inTop.clear()
    }

    fun process(labelScores: Map<String, Float>): Result {
        val top = labelScores.entries.sortedByDescending { it.value }.take(topK).map { it.key to it.value }
        val topSet = top.map { it.first }.toSet()
        val silent = top.firstOrNull()?.first == "Silence"

        val smoothed = HashMap<String, Float>()
        val hits = HashMap<String, Int>()
        for (s in sounds) {
            var g = 0f
            for ((label, w) in s.labels) {
                val v = (labelScores[label] ?: 0f) * w
                if (v > g) g = v
            }
            if (silent) g = 0f
            val r = raw.getOrPut(s.key) { ArrayDeque() }
            r.addLast(g); while (r.size > window) r.removeFirst()
            val t = inTop.getOrPut(s.key) { ArrayDeque() }
            t.addLast(!silent && s.labels.keys.any { it in topSet }); while (t.size > window) t.removeFirst()
            smoothed[s.key] = r.sum() / window // missing early windows count as 0 (no instant alerts)
            hits[s.key] = t.count { it }
        }

        val candidates = sounds.filter { (smoothed[it.key] ?: 0f) >= minEvidence && (hits[it.key] ?: 0) >= topHitsNeeded }
            .sortedByDescending { smoothed[it.key] ?: 0f }
        if (candidates.isEmpty()) return Result(smoothed, null, false, top)

        val winner = candidates[0]
        val ws = smoothed[winner.key] ?: 0f
        // Strongest other sound (candidate or not) for the margin test.
        val runner = sounds.filter { it.key != winner.key }.maxByOrNull { smoothed[it.key] ?: 0f }
        val rs = runner?.let { smoothed[it.key] } ?: 0f

        if (!winner.safetyCritical) {
            // Safety bias: a fire alarm / siren that is reasonably close behind takes over.
            val safety = candidates.firstOrNull { it.safetyCritical && (smoothed[it.key] ?: 0f) >= safetyRatio * ws }
            if (safety != null) return Result(smoothed, safety.key, false, top)
            if (runner != null && rs * margin > ws) {
                return if (runner.safetyCritical && (hits[runner.key] ?: 0) >= 1) Result(smoothed, runner.key, false, top)
                else Result(smoothed, null, true, top)
            }
        }
        return Result(smoothed, winner.key, false, top)
    }
}
