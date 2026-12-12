package com.hearme.app.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.hearme.app.data.SignTemplate

/** Landmarks of one frame in 0..1 image coordinates, for drawing. */
data class HandFrame(val hands: List<List<Pair<Float, Float>>>)

enum class SignSource { TRAINED_MODEL, TAUGHT }

data class SignGuess(val label: String, val confidence: Float, val source: SignSource = SignSource.TAUGHT)

/** Result of one recognition check. */
sealed interface SignCheck {
    /** No hand in view. */
    data object NoHand : SignCheck
    /** Hand in view but not enough frames yet. */
    data object Warming : SignCheck
    /** Hand in view, nothing matched well enough (or the model said "no sign"). */
    data class Unsupported(val best: SignGuess?) : SignCheck
    data class Sign(val guess: SignGuess) : SignCheck
}

/**
 * Sign mode (spec 8.4): camera frame -> MediaPipe hand landmarks (21 points per hand)
 * -> features ([SignFeatures]) -> classifier -> English word + confidence.
 *
 * MediaPipe only FINDS hands; it does not know any sign. Recognition comes from:
 *  1. A trained model (assets/sign_model.json, from tools/sign_training) - recognises the signs
 *     it was trained on, including moving signs, because it sees ~0.7 s of movement.
 *  2. Signs taught in the app (3+ examples each, nearest-neighbour match on hand shape) - works
 *     without any model, best for still hand shapes.
 * If neither matches confidently, the result is [SignCheck.Unsupported] - never a guess.
 */
class SignEngine(private val context: Context) {
    private var landmarker: HandLandmarker? = null
    private val frames = ArrayDeque<FloatArray>()
    @Volatile private var lastHandAt = 0L

    var onFrame: (HandFrame) -> Unit = {}

    /** Trained model, loaded once (null if not installed or invalid). */
    val model: SignModel? by lazy { if (SignModel.isAvailable(context)) SignModel.load(context).getOrNull() else null }

    /** Why the trained model could not be loaded (for the screen), or null. */
    val modelProblem: String? by lazy {
        if (!SignModel.isAvailable(context)) null
        else SignModel.load(context).exceptionOrNull()?.message
    }

    fun isModelAvailable(): Boolean =
        runCatching { context.assets.list("")?.contains(MODEL) == true }.getOrDefault(false)

    val isRunning: Boolean get() = landmarker != null

    fun start(): Boolean {
        if (landmarker != null) return true
        if (!isModelAvailable()) return false
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(2)
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .setResultListener { result: HandLandmarkerResult, _ -> handle(result) }
            .setErrorListener { /* shown as "no hand detected" */ }
            .build()
        landmarker = runCatching { HandLandmarker.createFromOptions(context, options) }.getOrNull()
        return landmarker != null
    }

    @Synchronized
    fun stop() {
        landmarker?.close()
        landmarker = null
        frames.clear()
    }

    @Synchronized
    fun clearBuffer() = frames.clear()

    private var lastTimestamp = 0L

    /** Called from CameraX ImageAnalysis (front camera). Always closes [image]. */
    fun analyze(image: ImageProxy) {
        val lm = landmarker
        if (lm == null) { image.close(); return }
        val rotated = try {
            val bitmap = image.toBitmap()
            val matrix = Matrix().apply {
                postRotate(image.imageInfo.rotationDegrees.toFloat())
                postScale(-1f, 1f) // mirror like a selfie, so "Left" is the signer's left hand
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            null
        } finally {
            image.close()
        }
        rotated ?: return
        // MediaPipe LIVE_STREAM needs strictly increasing timestamps.
        val ts = SystemClock.uptimeMillis().coerceAtLeast(lastTimestamp + 1)
        lastTimestamp = ts
        runCatching { lm.detectAsync(BitmapImageBuilder(rotated).build(), ts) }
    }

    @Synchronized
    private fun handle(result: HandLandmarkerResult) {
        val hands = result.landmarks().map { hand -> hand.map { it.x() to it.y() } }
        onFrame(HandFrame(hands))
        if (hands.isEmpty()) { frames.clear(); return }
        lastHandAt = SystemClock.uptimeMillis()
        val pts = result.landmarks().map { hand -> hand.map { Triple(it.x(), it.y(), it.z()) } }
        val sides = List(pts.size) { i -> result.handedness().getOrNull(i)?.firstOrNull()?.categoryName() }
        frames.addLast(SignFeatures.frame(pts, sides))
        while (frames.size > SignFeatures.WINDOW) frames.removeFirst()
    }

    /** Hand seen in the last 0.4 s. */
    fun handVisible(): Boolean = SystemClock.uptimeMillis() - lastHandAt < 400

    /** Averaged hand shape over the last ~0.5 s (taught signs), or null if no hand is in view. */
    @Synchronized
    fun currentFeatures(): FloatArray? {
        if (frames.size < TAUGHT_FRAMES / 2) return null
        return SignFeatures.mean(frames.toList().takeLast(TAUGHT_FRAMES))
    }

    /** Shape + movement over the last ~0.7 s (trained model / dataset export), or null. */
    @Synchronized
    fun sequenceFeatures(): FloatArray? = SignFeatures.sequence(frames.toList())

    @Synchronized
    fun frameCount(): Int = frames.size

    /** One recognition check (call a few times per second). */
    fun check(templates: List<SignTemplate>): SignCheck {
        if (!handVisible()) return SignCheck.NoHand
        var best: SignGuess? = null

        model?.let { m ->
            val seq = sequenceFeatures() ?: return SignCheck.Warming
            val p = m.predict(seq)
            val i = p.indices.maxByOrNull { p[it] } ?: return@let
            val label = m.labels[i]
            if (label != SignModel.NONE_LABEL) best = SignGuess(SignModel.displayLabel(label), p[i], SignSource.TRAINED_MODEL)
            else if (p[i] >= MODEL_THRESHOLD) return SignCheck.Unsupported(null)
        }
        val trained = best
        if (trained != null && trained.confidence >= MODEL_THRESHOLD) return SignCheck.Sign(trained)

        val f = currentFeatures() ?: return SignCheck.Warming
        var taught: SignGuess? = null
        for (t in templates) {
            val s = t.samples.maxOfOrNull { SoundEngine.cosine(f, it) } ?: continue
            if (taught == null || s > taught.confidence) taught = SignGuess(t.label, s, SignSource.TAUGHT)
        }
        if (taught != null && taught.confidence >= MATCH_THRESHOLD) return SignCheck.Sign(taught)
        return SignCheck.Unsupported(trained ?: taught)
    }

    companion object {
        const val MODEL = "hand_landmarker.task"
        const val TAUGHT_FRAMES = 12
        /** Taught signs: cosine similarity needed (unchanged from 1.0). */
        const val MATCH_THRESHOLD = 0.90f
        const val SURE_THRESHOLD = 0.95f
        /** Trained model: probability needed. Check with your own test set (train script prints it). */
        const val MODEL_THRESHOLD = 0.70f
    }
}
