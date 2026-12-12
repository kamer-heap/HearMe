package com.hearme.app.ml

import kotlin.math.sqrt

/**
 * Hand features shared by live recognition, taught signs and training-data export.
 * tools/sign_training/extract_from_videos.py computes EXACTLY the same numbers in Python; if you
 * change anything here, change it there too and retrain.
 *
 * Per frame (126 numbers): 2 hands x 21 landmarks x (x, y, z).
 *  - Slot 0 = hand labelled "Left", slot 1 = any other hand. The camera image is mirrored first
 *    (selfie view), so labels match what the signer sees.
 *  - Each point is relative to that hand's wrist and divided by the hand's size (largest
 *    wrist-to-point distance in x/y), so distance to the camera does not matter.
 *  - A missing hand is all zeros.
 * Sequence (378 numbers) over the last [WINDOW] frames with a hand: mean, standard deviation and
 * (last - first) of each of the 126 numbers - shape AND movement of the sign.
 */
object SignFeatures {
    const val FRAME_SIZE = 126
    const val SEQUENCE_SIZE = FRAME_SIZE * 3
    const val WINDOW = 20
    const val MIN_FRAMES = 15
    const val FEATURE_NAME = "seq_stats_v1"

    /** [hands]: per hand, 21 (x, y, z) points; [handedness]: "Left"/"Right" per hand. */
    fun frame(hands: List<List<Triple<Float, Float, Float>>>, handedness: List<String?>): FloatArray {
        val out = FloatArray(FRAME_SIZE)
        val usedSlots = BooleanArray(2)
        hands.forEachIndexed { i, hand ->
            if (hand.size < 21) return@forEachIndexed
            var slot = if (handedness.getOrNull(i) == "Left") 0 else 1
            if (usedSlots[slot]) slot = 1 - slot // two hands with the same label
            if (usedSlots[slot]) return@forEachIndexed
            usedSlots[slot] = true
            val (wx, wy, wz) = hand[0]
            var scale = 0f
            for (p in hand) {
                val d = sqrt((p.first - wx) * (p.first - wx) + (p.second - wy) * (p.second - wy))
                if (d > scale) scale = d
            }
            if (scale == 0f) scale = 1f
            for (j in 0 until 21) {
                val p = hand[j]
                val base = slot * 63 + j * 3
                out[base] = (p.first - wx) / scale
                out[base + 1] = (p.second - wy) / scale
                out[base + 2] = (p.third - wz) / scale
            }
        }
        return out
    }

    /** Mean of frames (used by signs taught in the app, version 1.0 format). */
    fun mean(frames: List<FloatArray>): FloatArray {
        val m = FloatArray(FRAME_SIZE)
        frames.forEach { f -> for (i in 0 until FRAME_SIZE) m[i] += f[i] / frames.size }
        return m
    }

    /** mean + std + (last - first) of each frame value; null if fewer than [MIN_FRAMES]. */
    fun sequence(frames: List<FloatArray>): FloatArray? {
        if (frames.size < MIN_FRAMES) return null
        val n = frames.size
        val out = FloatArray(SEQUENCE_SIZE)
        for (i in 0 until FRAME_SIZE) {
            var s = 0f
            for (f in frames) s += f[i]
            val mean = s / n
            var v = 0f
            for (f in frames) v += (f[i] - mean) * (f[i] - mean)
            out[i] = mean
            out[FRAME_SIZE + i] = sqrt(v / n)
            out[2 * FRAME_SIZE + i] = frames.last()[i] - frames.first()[i]
        }
        return out
    }
}
