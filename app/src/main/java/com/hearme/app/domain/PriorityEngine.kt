package com.hearme.app.domain

import com.hearme.app.data.SoundProfile
import com.hearme.app.data.isCustom

/** A sound that should become an alert (or a silent history entry for LOW). */
data class Decision(
    val profile: SoundProfile,
    val severity: Severity,
    val confidence: Float,
    /** True when the score is only just above threshold: shown as "Possible doorbell" (DP7). */
    val possible: Boolean,
)

/**
 * Turns per-window detector scores into alert decisions.
 * Mode x severity x cooldown x user settings (spec 8, Figure 3).
 *
 * - N-of-M: a sound must be above threshold in [needHits] of the last [windowCount] windows.
 * - Cooldown: the same sound does not alert again for [cooldownMs].
 * - Mute: profile.muteUntil is respected.
 * Values are starting points to tune with real recordings (spec 6.4).
 */
class PriorityEngine(
    private val windowCount: Int = 3,
    private val needHits: Int = 2,
    private val cooldownMs: Long = 30_000,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val hits = HashMap<Long, ArrayDeque<Boolean>>()
    private val lastAlertAt = HashMap<Long, Long>()

    fun evaluate(scores: Map<Long, Float>, profiles: List<SoundProfile>, mode: Mode): List<Decision> {
        val t = now()
        val out = mutableListOf<Decision>()
        for (p in profiles) {
            val score = scores[p.id] ?: 0f
            val threshold = thresholdFor(p)
            val window = hits.getOrPut(p.id) { ArrayDeque() }
            window.addLast(score >= threshold)
            while (window.size > windowCount) window.removeFirst()

            if (!p.enabled || p.muteUntil > t) continue
            val severity = p.severityFor(mode)
            if (severity == Severity.OFF) continue
            if (window.count { it } < needHits) continue
            val last = lastAlertAt[p.id] ?: 0L
            if (t - last < cooldownMs) continue

            lastAlertAt[p.id] = t
            window.clear()
            out += Decision(p, severity, score, possible = score < threshold + POSSIBLE_MARGIN)
        }
        return out.sortedByDescending { it.severity.rank }
    }

    fun reset() {
        hits.clear()
        lastAlertAt.clear()
    }

    companion object {
        const val POSSIBLE_MARGIN = 0.12f

        /**
         * Higher sensitivity = lower threshold.
         * Built-in sounds: threshold on the SMOOTHED, winner-only score from SoundDetector.
         * 0.40 at the lowest sensitivity, 0.275 at the default (0.5), 0.15 at the highest.
         * The old range (0.55..0.20, default 0.375) was applied to every label independently and
         * was too strict for sounds a few metres away, whose correct-class YAMNet score is often
         * 0.2-0.4. These are STARTING values: check them on your phone with Settings > Sound check
         * and with tools/sound_eval (see TESTING.md) before relying on them.
         * Custom sounds use cosine similarity of score vectors, so a higher scale (unchanged).
         */
        fun thresholdFor(p: SoundProfile): Float =
            if (p.isCustom()) 0.93f - 0.13f * p.sensitivity
            else 0.40f - 0.25f * p.sensitivity
    }
}