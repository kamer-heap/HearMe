package com.hearme.app.ml

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class SpeechError { NO_SERVICE, NO_INTERNET, MIC_BUSY, PERMISSION, LANGUAGE }

/** What the captions engine is doing right now (shown as a status chip). */
enum class CaptionState { IDLE, STARTING, LISTENING, HEARING_SPEECH }

/**
 * Live captions with Android's SpeechRecognizer (spec 8.3).
 *
 * Fixes compared with version 1.0 ("Talk not working"):
 *  - Version 1.0 restarted the recogniser immediately inside onResults/onError. Many phones
 *    answer that with ERROR_RECOGNIZER_BUSY or ERROR_CLIENT, which the old code either looped on
 *    or treated as "microphone busy" and stopped. Now a restart waits [RESTART_DELAY_MS], and a
 *    busy/client error destroys and re-creates the recogniser (up to [MAX_RECOVERIES] times in a
 *    row) before giving up with a clear message.
 *  - "Prefer offline" + Urdu (the old default) fails on most phones because no offline Urdu model
 *    is installed. When on-device recognition is not available for the language, the error now
 *    says so and the screen offers to allow online captions (with consent) or switch language.
 *  - Everything runs on the main thread, as SpeechRecognizer requires.
 * Urdu (ur-PK) and code-mixed quality depends on the phone: benchmark WER before relying on it.
 */
class SpeechEngine(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (text: String, confidence: Float?) -> Unit,
    private val onFail: (SpeechError) -> Unit,
    private val onState: (CaptionState) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var running = false
    private var language = "en-US"
    private var preferOffline = true
    private var recoveries = 0

    fun isAvailable() = SpeechRecognizer.isRecognitionAvailable(context)

    fun isRunning() = running

    fun start(language: String, allowOnline: Boolean) {
        main.post {
            this.language = language
            this.preferOffline = !allowOnline
            if (!isAvailable()) { onFail(SpeechError.NO_SERVICE); return@post }
            running = true
            recoveries = 0
            onState(CaptionState.STARTING)
            createRecognizer()
            listen()
        }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        main.post {
            running = false
            destroyRecognizer()
            onState(CaptionState.IDLE)
        }
    }

    private fun createRecognizer() {
        destroyRecognizer()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply { setRecognitionListener(listener) }
    }

    private fun destroyRecognizer() {
        recognizer?.let { r ->
            runCatching { r.cancel() }
            runCatching { r.destroy() }
        }
        recognizer = null
    }

    private fun listen() {
        if (!running) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        val r = recognizer ?: run { createRecognizer(); recognizer } ?: return
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            recover()
        }
    }

    private fun restartSoon() {
        if (!running) return
        main.postDelayed({ listen() }, RESTART_DELAY_MS)
    }

    /** Busy/client errors: throw the recogniser away and start a fresh one. */
    private fun recover() {
        if (!running) return
        recoveries++
        if (recoveries > MAX_RECOVERIES) {
            running = false
            destroyRecognizer()
            onState(CaptionState.IDLE)
            onFail(SpeechError.MIC_BUSY)
            return
        }
        main.postDelayed({
            if (running) { createRecognizer(); listen() }
        }, RESTART_DELAY_MS * 2)
    }

    private fun failAndStop(e: SpeechError) {
        running = false
        destroyRecognizer()
        onState(CaptionState.IDLE)
        onFail(e)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = onState(CaptionState.LISTENING)
        override fun onBeginningOfSpeech() = onState(CaptionState.HEARING_SPEECH)
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() = onState(CaptionState.LISTENING)
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                ?.takeIf { it.isNotBlank() }?.let(onPartial)
        }

        override fun onResults(results: Bundle?) {
            recoveries = 0
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            val conf = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()?.takeIf { it >= 0f }
            if (!text.isNullOrBlank()) onFinal(text, conf)
            onPartial("")
            restartSoon()
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    onPartial(""); restartSoon() // nobody spoke: keep listening
                }
                SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> recover()
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    failAndStop(if (preferOffline) SpeechError.LANGUAGE else SpeechError.NO_INTERNET)
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> failAndStop(SpeechError.PERMISSION)
                SpeechRecognizer.ERROR_AUDIO -> recover()
                // 12 = LANGUAGE_NOT_SUPPORTED, 13 = LANGUAGE_UNAVAILABLE (API 31+)
                12, 13 -> failAndStop(SpeechError.LANGUAGE)
                else -> recover()
            }
        }
    }

    companion object {
        const val RESTART_DELAY_MS = 250L
        const val MAX_RECOVERIES = 5
    }
}
