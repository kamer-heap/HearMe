package com.hearme.app.ml

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import com.hearme.app.data.SoundProfile
import com.hearme.app.data.isCustom
import com.hearme.app.domain.BuiltInSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.tensorflow.lite.support.audio.TensorAudio
import org.tensorflow.lite.task.audio.classifier.AudioClassifier
import kotlin.math.log10
import kotlin.math.sqrt

class ModelMissingException : Exception("yamnet.tflite not found in assets")

/** The microphone could not be opened (busy, refused, or no microphone). */
class MicUnavailableException(msg: String) : Exception(msg)

/** The microphone opened but only delivers digital silence: Android gave it to another app. */
class MicSilencedException : Exception("microphone delivers only zeros")

/**
 * One analysed window (about 0.975 s of audio, produced every 0.5 s).
 * [scores]: label name -> score for all 521 YAMNet classes.
 * [vector]: the same scores by class index (used for custom-sound fingerprints).
 */
class SoundFrame(
    val scores: Map<String, Float>,
    val vector: FloatArray,
    /** Loudness of the newest 0.5 s, in dBFS (0 = loudest possible, about -90 = silence). */
    val levelDb: Float,
)

/**
 * On-device sound detection with YAMNet (spec 8.2).
 *
 * Capture is done here (not with the Task Library's createAudioRecord()) so that HearMe controls
 * the microphone set-up. Fixes compared with version 1.0:
 *  - Audio source: UNPROCESSED when the phone supports it, else VOICE_RECOGNITION (Android
 *    requires noise suppression and automatic gain to be OFF for it), else MIC. Platform noise
 *    suppressor / AGC / echo canceller effects are switched off when present. Phone-call style
 *    processing removes steady tones such as alarms and doorbells.
 *  - Format fallbacks: 16 kHz float, then 16 kHz 16-bit, then 48 kHz with 3:1 decimation.
 *  - Optional gain for quiet (distant) sounds: quiet windows are raised towards -26 dBFS, at most
 *    x8 (+18 dB), never for near-silence. Same-phone playback is loud; real-world sounds a room
 *    away are often 20-30 dB quieter and scored much lower by YAMNet.
 *  - Scores are read by LABEL NAME, not by list position, so the label mapping cannot drift.
 *  - Digital silence for 5 s (Android silences an app when another app records) is reported
 *    instead of pretending to listen.
 * Raw audio is only held in memory, never saved (NFR-04).
 */
class SoundEngine(private val context: Context) {
    @Volatile private var classifier: AudioClassifier? = null

    /** Label names by YAMNet class index, filled from the model. */
    @Volatile var labels: List<String> = emptyList()
        private set

    /** Which microphone set-up is in use, for the Sound check screen. */
    @Volatile var micDescription: String = "-"
        private set

    /** Running average of "nothing detected" windows, used to reject background for custom sounds. */
    private var background: FloatArray? = null

    fun isModelAvailable(): Boolean =
        runCatching { context.assets.list("")?.contains(MODEL) == true }.getOrDefault(false)

    /** HearMe labels that this model does not have (should be empty with the official YAMNet). */
    fun missingLabels(): List<String> =
        if (labels.isEmpty()) emptyList() else BuiltInSounds.allLabels.filter { it !in labels }.sorted()

    @Synchronized
    private fun classifier(): AudioClassifier {
        classifier?.let { return it }
        if (!isModelAvailable()) throw ModelMissingException()
        val c = AudioClassifier.createFromFile(context, MODEL)
        classifier = c
        return c
    }

    private fun analyse(c: AudioClassifier, tensor: TensorAudio): Pair<Map<String, Float>, FloatArray> {
        val cats = c.classify(tensor).firstOrNull()?.categories.orEmpty()
        val byName = HashMap<String, Float>(cats.size * 2)
        cats.forEach { byName[it.label] = it.score }
        val maxIndex = cats.maxOfOrNull { it.index } ?: -1
        val indexed = maxIndex + 1 == cats.size // every class has its own index
        if (labels.isEmpty() && cats.isNotEmpty()) {
            labels = if (indexed) {
                val arr = Array(cats.size) { "" }
                cats.forEach { arr[it.index] = it.label }
                arr.toList()
            } else cats.map { it.label }.sorted()
        }
        val v = FloatArray(labels.size)
        if (indexed) cats.forEach { if (it.index < v.size) v[it.index] = it.score }
        else labels.forEachIndexed { i, l -> v[i] = byName[l] ?: 0f }
        return byName to v
    }

    // ------------------------------------------------------------------ microphone

    private class Mic(
        val record: AudioRecord,
        val float: Boolean,
        /** 1 = native rate equals model rate; 3 = 48 kHz decimated to 16 kHz. */
        val decimate: Int,
        val description: String,
    ) {
        private var shorts = ShortArray(0)
        private var floats = FloatArray(0)

        /** Fills [out] completely with model-rate samples in -1..1, or returns false. */
        fun readFully(out: FloatArray): Boolean {
            val need = out.size * decimate
            if (float) {
                if (floats.size < need) floats = FloatArray(need)
                var got = 0
                while (got < need) {
                    val n = record.read(floats, got, need - got, AudioRecord.READ_BLOCKING)
                    if (n <= 0) return false
                    got += n
                }
                for (i in out.indices) {
                    var s = 0f
                    for (k in 0 until decimate) s += floats[i * decimate + k]
                    out[i] = s / decimate
                }
            } else {
                if (shorts.size < need) shorts = ShortArray(need)
                var got = 0
                while (got < need) {
                    val n = record.read(shorts, got, need - got)
                    if (n <= 0) return false
                    got += n
                }
                for (i in out.indices) {
                    var s = 0f
                    for (k in 0 until decimate) s += shorts[i * decimate + k] / 32768f
                    out[i] = s / decimate
                }
            }
            return true
        }

        fun release() {
            runCatching { record.stop() }
            record.release()
        }
    }

    private fun unprocessedSupported(): Boolean = runCatching {
        context.getSystemService(AudioManager::class.java)
            ?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun openMic(modelRate: Int): Mic {
        val sources = buildList {
            if (unprocessedSupported()) add(MediaRecorder.AudioSource.UNPROCESSED to "unprocessed")
            add(MediaRecorder.AudioSource.VOICE_RECOGNITION to "voice-recognition")
            add(MediaRecorder.AudioSource.MIC to "mic")
        }
        val formats = listOf(
            Triple(modelRate, AudioFormat.ENCODING_PCM_FLOAT, 1),
            Triple(modelRate, AudioFormat.ENCODING_PCM_16BIT, 1),
            Triple(modelRate * 3, AudioFormat.ENCODING_PCM_16BIT, 3),
        )
        var lastError = "no microphone"
        for ((src, srcName) in sources) {
            for ((rate, enc, dec) in formats) {
                val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, enc)
                if (min <= 0) continue
                val bytesPerSample = if (enc == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                val buffer = maxOf(min * 2, rate * bytesPerSample) // at least 1 s of audio
                val rec = try {
                    AudioRecord(src, rate, AudioFormat.CHANNEL_IN_MONO, enc, buffer)
                } catch (e: Exception) {
                    lastError = e.message ?: e.toString(); continue
                }
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release(); continue
                }
                disablePlatformEffects(rec.audioSessionId)
                try {
                    rec.startRecording()
                } catch (e: Exception) {
                    rec.release(); lastError = e.message ?: e.toString(); continue
                }
                if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    rec.release(); lastError = "recording did not start"; continue
                }
                val desc = "$srcName, ${rate / 1000} kHz, ${if (enc == AudioFormat.ENCODING_PCM_FLOAT) "float" else "16-bit"}"
                return Mic(rec, enc == AudioFormat.ENCODING_PCM_FLOAT, dec, desc)
            }
        }
        throw MicUnavailableException(lastError)
    }

    private fun disablePlatformEffects(session: Int) {
        runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(session)?.enabled = false }
        runCatching { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(session)?.enabled = false }
        runCatching { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(session)?.enabled = false }
    }

    // ------------------------------------------------------------------ streaming

    /**
     * Continuous analysis: one [SoundFrame] every 0.5 s. Throws [ModelMissingException],
     * [MicUnavailableException], [MicSilencedException] or SecurityException.
     * [onLevel] is called every 0.5 s with the current dBFS, even before the first window.
     */
    fun frames(boostQuiet: Boolean, onLevel: (Float) -> Unit = {}): Flow<SoundFrame> = flow {
        val c = classifier()
        val tensor = c.createInputTensorAudio()
        val rate = tensor.format.sampleRate
        val win = tensor.tensorBuffer.flatSize
        val hop = rate / 2
        val mic = openMic(rate)
        micDescription = mic.description
        val ring = FloatArray(win)
        val chunk = FloatArray(hop)
        val input = FloatArray(win)
        var filled = 0
        var zeroHops = 0
        try {
            while (currentCoroutineContext().isActive) {
                if (!mic.readFully(chunk)) throw MicUnavailableException("read failed")
                val db = dbfs(chunk)
                onLevel(db)
                zeroHops = if (chunk.all { it == 0f }) zeroHops + 1 else 0
                if (zeroHops >= SILENCE_HOPS) throw MicSilencedException()

                System.arraycopy(ring, hop, ring, 0, win - hop)
                System.arraycopy(chunk, 0, ring, win - hop, hop)
                filled = minOf(win, filled + hop)
                if (filled < win) continue

                if (boostQuiet) applyGain(ring, input) else System.arraycopy(ring, 0, input, 0, win)
                tensor.load(input)
                val (byName, vector) = analyse(c, tensor)
                emit(SoundFrame(byName, vector, db))
            }
        } finally {
            mic.release()
        }
    }.flowOn(Dispatchers.IO)

    /** Scores for user-trained sounds (cosine similarity to their recorded fingerprints). */
    fun scoreCustom(frame: SoundFrame, profiles: List<SoundProfile>): Map<Long, Float> {
        val out = HashMap<Long, Float>()
        val v = frame.vector
        val bg = background
        val silent = topLabel(v) == "Silence"
        for (p in profiles) {
            if (!p.isCustom()) continue
            if (silent) { out[p.id] = 0f; continue }
            val best = p.embeddings.maxOfOrNull { cosine(v, it) } ?: 0f
            val bgSim = bg?.let { b -> p.embeddings.maxOfOrNull { cosine(b, it) } } ?: 0f
            // Must be clearly closer to the sample than the room background is.
            out[p.id] = if (best - bgSim < 0.04f) 0f else best
        }
        return out
    }

    /** Called when a window produced no alert, to learn what "quiet" sounds like here. */
    fun updateBackground(v: FloatArray) {
        val b = background
        background = if (b == null || b.size != v.size) v.copyOf()
        else FloatArray(v.size) { i -> b[i] * 0.95f + v[i] * 0.05f }
    }

    fun resetBackground() { background = null }

    fun topLabel(v: FloatArray): String? =
        v.indices.maxByOrNull { v[it] }?.let { labels.getOrNull(it) }

    /**
     * Record [seconds] of audio and turn it into one averaged score vector (one training sample).
     * Uses the same microphone set-up as live listening, so fingerprints match.
     * The caller must make sure the monitoring service is not using the mic.
     */
    suspend fun recordSample(seconds: Float = 3f, boostQuiet: Boolean = true, onLevel: (Float) -> Unit = {}): FloatArray =
        withContext(Dispatchers.IO) {
            val c = classifier()
            val tensor = c.createInputTensorAudio()
            val rate = tensor.format.sampleRate
            val total = (rate * seconds).toInt()
            val mic = openMic(rate)
            val audio = FloatArray(total)
            val chunk = FloatArray(rate / 10)
            try {
                var read = 0
                while (read < total && isActive) {
                    if (!mic.readFully(chunk)) break
                    val n = minOf(chunk.size, total - read)
                    System.arraycopy(chunk, 0, audio, read, n)
                    var sum = 0f
                    for (i in 0 until n) sum += chunk[i] * chunk[i]
                    onLevel(sqrt(sum / n))
                    read += n
                }
            } finally {
                mic.release()
            }
            val win = tensor.tensorBuffer.flatSize
            val hop = win / 2
            val vectors = mutableListOf<FloatArray>()
            val buf = FloatArray(win)
            var start = 0
            while (start + win <= audio.size) {
                val slice = audio.copyOfRange(start, start + win)
                if (boostQuiet) applyGain(slice, buf) else System.arraycopy(slice, 0, buf, 0, win)
                tensor.load(buf)
                vectors += analyse(c, tensor).second
                start += hop
            }
            if (vectors.isEmpty()) {
                tensor.load(audio)
                vectors += analyse(c, tensor).second
            }
            val mean = FloatArray(vectors[0].size)
            vectors.forEach { v -> for (i in mean.indices) mean[i] += v.getOrElse(i) { 0f } / vectors.size }
            mean
        }

    fun isMostlySilence(v: FloatArray): Boolean = topLabel(v) == "Silence"

    companion object {
        const val MODEL = "yamnet.tflite"
        /** 10 x 0.5 s = 5 s of exact digital zeros. */
        const val SILENCE_HOPS = 10
        private const val TARGET_RMS = 0.05f   // about -26 dBFS
        private const val MAX_GAIN = 8f        // +18 dB
        private const val GATE_RMS = 0.0015f   // about -56 dBFS: below this, do not amplify (room hiss)

        fun cosine(a: FloatArray, b: FloatArray): Float {
            val n = minOf(a.size, b.size)
            var dot = 0f; var na = 0f; var nb = 0f
            for (i in 0 until n) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
            return if (na == 0f || nb == 0f) 0f else dot / (sqrt(na) * sqrt(nb))
        }

        fun dbfs(x: FloatArray): Float {
            var s = 0.0
            for (v in x) s += (v * v).toDouble()
            val rms = sqrt(s / x.size.coerceAtLeast(1))
            return if (rms <= 1e-9) -120f else (20 * log10(rms)).toFloat()
        }

        /** Raise quiet windows towards TARGET_RMS (max x8), leave loud ones and near-silence alone. */
        fun applyGain(src: FloatArray, dst: FloatArray) {
            var s = 0.0
            for (v in src) s += (v * v).toDouble()
            val rms = sqrt(s / src.size).toFloat()
            val gain = if (rms < GATE_RMS || rms >= TARGET_RMS) 1f else (TARGET_RMS / rms).coerceAtMost(MAX_GAIN)
            for (i in src.indices) dst[i] = (src[i] * gain).coerceIn(-1f, 1f)
        }
    }
}
