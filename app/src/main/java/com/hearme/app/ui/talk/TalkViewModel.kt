package com.hearme.app.ui.talk

import android.media.AudioAttributes
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearme.app.HearMeApp
import com.hearme.app.data.Message
import com.hearme.app.data.SignTemplate
import com.hearme.app.data.UserPreferences
import com.hearme.app.domain.MessageSource
import com.hearme.app.domain.SignSentenceBuilder
import com.hearme.app.ml.CaptionState
import com.hearme.app.ml.HandFrame
import com.hearme.app.ml.SignCheck
import com.hearme.app.ml.SignDataset
import com.hearme.app.ml.SignEngine
import com.hearme.app.ml.SignFeatures
import com.hearme.app.ml.SignGuess
import com.hearme.app.ml.SpeechEngine
import com.hearme.app.ml.SpeechError
import com.hearme.app.service.ListeningState
import com.hearme.app.service.ListeningStatus
import com.hearme.app.service.SoundMonitorService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class TtsProblem { NOT_READY, VOICE_MISSING, NO_ENGINE }

/** What the sign screen tells the user right now. */
enum class SignStatus { STOPPED, STARTING, NO_HAND, READING, RECOGNISED, UNSUPPORTED, CAMERA_ERROR }

@OptIn(ExperimentalCoroutinesApi::class)
class TalkViewModel(private val app: HearMeApp) : ViewModel() {
    val prefs = app.settings.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences(onboardingDone = true))

    // ---- Conversation ----
    private val sessionStart = MutableStateFlow(System.currentTimeMillis() - 30 * 60_000L)
    val messages = sessionStart.flatMapLatest { app.db.messages().observeSince(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearConversation() { sessionStart.value = System.currentTimeMillis() } // kept in History

    // ---- Live captions ----
    private val _partial = MutableStateFlow("")
    val partial = _partial.asStateFlow()
    private val _captionsOn = MutableStateFlow(false)
    val captionsOn = _captionsOn.asStateFlow()
    private val _captionState = MutableStateFlow(CaptionState.IDLE)
    val captionState = _captionState.asStateFlow()
    private val _captionError = MutableStateFlow<SpeechError?>(null)
    val captionError = _captionError.asStateFlow()
    private var pausedSoundAlerts = false

    private val speech by lazy {
        SpeechEngine(
            app,
            onPartial = { _partial.value = it },
            onFinal = { text, conf ->
                viewModelScope.launch {
                    app.db.messages().insert(Message(source = MessageSource.SPEECH, text = text, speakerLabel = "them", confidence = conf))
                }
            },
            onFail = { e -> _captionError.value = e; _captionsOn.value = false; resumeSoundAlerts() },
            onState = { _captionState.value = it },
        )
    }

    fun startCaptions() {
        if (_captionsOn.value) return
        _captionError.value = null
        // Sound detection and captions cannot share the microphone; pause alerts and say so (DP8).
        if (ListeningState.status.value == ListeningStatus.On || ListeningState.status.value == ListeningStatus.Starting) {
            SoundMonitorService.send(app, SoundMonitorService.ACTION_PAUSE_CAPTURE)
            pausedSoundAlerts = true
        }
        _captionsOn.value = true
        _captionState.value = CaptionState.STARTING
        val p = prefs.value
        viewModelScope.launch {
            delay(400) // give the service a moment to release the mic
            if (_captionsOn.value) speech.start(p.captionLanguage, p.cloudCaptionsEnabled)
        }
    }

    fun stopCaptions() {
        if (!_captionsOn.value && !pausedSoundAlerts) return
        speech.stop()
        _captionsOn.value = false
        _partial.value = ""
        resumeSoundAlerts()
    }

    private fun resumeSoundAlerts() {
        if (pausedSoundAlerts) {
            pausedSoundAlerts = false
            SoundMonitorService.send(app, SoundMonitorService.ACTION_RESUME_CAPTURE)
        }
    }

    fun setCaptionLanguage(lang: String) = viewModelScope.launch {
        app.settings.setCaptionLanguage(lang)
        if (_captionsOn.value) {
            speech.stop()
            delay(300)
            speech.start(lang, prefs.value.cloudCaptionsEnabled)
        }
    }

    /** User agreed (consent dialog) to online captions after on-device recognition failed. */
    fun allowOnlineAndRetry() = viewModelScope.launch {
        app.settings.setCloudCaptions(true)
        _captionError.value = null
        delay(200)
        startCaptions()
    }

    fun changeCaptionSize(delta: Int) = viewModelScope.launch { app.settings.setCaptionTextSp(prefs.value.captionTextSp + delta) }

    // ---- Type to speak ----
    private val _ttsProblem = MutableStateFlow<TtsProblem?>(TtsProblem.NOT_READY)
    val ttsProblem = _ttsProblem.asStateFlow()
    private val _speaking = MutableStateFlow(false)
    val speaking = _speaking.asStateFlow()
    /** Text typed before the voice engine was ready; spoken as soon as it is. */
    private var pending: String? = null
    private val audio = app.getSystemService(AudioManager::class.java)

    private val tts: TextToSpeech = TextToSpeech(app) { status ->
        if (status == TextToSpeech.SUCCESS) {
            _ttsProblem.value = null
            pending?.let { pending = null; speakNow(it) }
        } else {
            _ttsProblem.value = TtsProblem.NO_ENGINE
        }
    }

    init {
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { _speaking.value = true }
            override fun onDone(utteranceId: String?) { _speaking.value = false }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { _speaking.value = false }
        })
    }

    /** True when the media volume is 0, so spoken output would be silent. */
    fun isVolumeMuted(): Boolean = (audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) == 0

    fun raiseVolume() {
        val a = audio ?: return
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        a.setStreamVolume(AudioManager.STREAM_MUSIC, (max * 0.7f).toInt().coerceAtLeast(1), AudioManager.FLAG_SHOW_UI)
    }

    fun speak(text: String, source: MessageSource = MessageSource.TYPED) {
        val t = text.trim()
        if (t.isEmpty()) return
        when (_ttsProblem.value) {
            TtsProblem.NOT_READY -> pending = t // spoken as soon as the engine is ready
            TtsProblem.NO_ENGINE -> Unit
            else -> speakNow(t)
        }
        viewModelScope.launch { app.db.messages().insert(Message(source = source, text = t, speakerLabel = "me")) }
    }

    private fun speakNow(t: String) {
        val urdu = t.any { it in '؀'..'ۿ' }
        val wanted = if (urdu) Locale("ur", "PK") else Locale.US
        var result = tts.setLanguage(wanted)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Urdu voice not installed: say so, and fall back to the phone's default voice
            // instead of staying silent (version 1.0 stayed silent).
            _ttsProblem.value = TtsProblem.VOICE_MISSING
            result = tts.setLanguage(Locale.getDefault())
            if (result < 0) tts.setLanguage(Locale.US)
        } else if (_ttsProblem.value == TtsProblem.VOICE_MISSING) {
            _ttsProblem.value = null
        }
        tts.setSpeechRate(prefs.value.ttsSpeed)
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "hm-${System.currentTimeMillis()}")
    }

    fun stopSpeaking() { tts.stop(); _speaking.value = false }

    /** Save without speaking (for "Show card" use). */
    fun addMine(text: String, source: MessageSource) = viewModelScope.launch {
        if (text.isNotBlank()) app.db.messages().insert(Message(source = source, text = text.trim(), speakerLabel = "me"))
    }

    fun setTtsSpeed(v: Float) = viewModelScope.launch { app.settings.setTtsSpeed(v) }

    fun setQuickPhrases(list: List<String>) = viewModelScope.launch { app.settings.setQuickPhrases(list) }

    // ---- Sign to text (beta) ----
    val signEngine: SignEngine get() = app.signEngine
    val dataset = SignDataset(app)
    val templates = app.db.signs().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val _hands = MutableStateFlow(HandFrame(emptyList()))
    val hands = _hands.asStateFlow()
    private val _guess = MutableStateFlow<SignGuess?>(null)
    val guess = _guess.asStateFlow()
    private val _signStatus = MutableStateFlow(SignStatus.STOPPED)
    val signStatus = _signStatus.asStateFlow()
    private val sentenceBuilder = SignSentenceBuilder()
    private val _sentence = MutableStateFlow("")
    val sentence = _sentence.asStateFlow()
    private val _datasetCounts = MutableStateFlow(dataset.counts())
    val datasetCounts = _datasetCounts.asStateFlow()
    private var signJob: Job? = null

    /** Starts hand tracking and recognition. Returns false if the hand model is missing. */
    fun startSign(): Boolean {
        _signStatus.value = SignStatus.STARTING
        val ok = signEngine.start()
        if (!ok) { _signStatus.value = SignStatus.CAMERA_ERROR; return false }
        signEngine.onFrame = { _hands.value = it }
        signJob?.cancel()
        signJob = viewModelScope.launch {
            var last: String? = null
            var streak = 0
            while (isActive) {
                delay(CHECK_MS)
                when (val c = signEngine.check(templates.value)) {
                    SignCheck.NoHand -> {
                        _signStatus.value = SignStatus.NO_HAND
                        streak = 0; last = null
                        sentenceBuilder.gap()
                    }
                    SignCheck.Warming -> _signStatus.value = SignStatus.READING
                    is SignCheck.Unsupported -> {
                        streak = 0; last = null
                        sentenceBuilder.gap()
                        _signStatus.value = SignStatus.UNSUPPORTED
                    }
                    is SignCheck.Sign -> {
                        val g = c.guess
                        // Same sign in [STABLE_CHECKS] checks in a row before it counts (no flicker).
                        if (g.label == last) streak++ else { last = g.label; streak = 1 }
                        if (streak >= STABLE_CHECKS) {
                            _guess.value = g
                            _signStatus.value = SignStatus.RECOGNISED
                            if (sentenceBuilder.offer(g.label, System.currentTimeMillis())) _sentence.value = sentenceBuilder.text()
                        } else {
                            _signStatus.value = SignStatus.READING
                        }
                    }
                }
            }
        }
        return true
    }

    fun stopSign() {
        signJob?.cancel()
        signJob = null
        signEngine.onFrame = {}
        signEngine.stop()
        _hands.value = HandFrame(emptyList())
        _signStatus.value = SignStatus.STOPPED
    }

    fun cameraFailed() { _signStatus.value = SignStatus.CAMERA_ERROR }

    fun clearGuess() { _guess.value = null }

    fun clearSentence() { sentenceBuilder.clear(); _sentence.value = ""; _guess.value = null }

    fun undoWord() { sentenceBuilder.undo(); _sentence.value = sentenceBuilder.text() }

    fun speakSentence() {
        val s = _sentence.value
        if (s.isNotBlank()) speak(s, MessageSource.SIGN)
    }

    /** Capture the current hand shape as one example for a taught sign. Null if no hand is visible. */
    fun captureSample(): FloatArray? = signEngine.currentFeatures()

    fun saveSign(label: String, samples: List<FloatArray>) = viewModelScope.launch {
        app.db.signs().insert(SignTemplate(label = label.trim(), samples = samples))
    }

    fun deleteSign(t: SignTemplate) = viewModelScope.launch { app.db.signs().delete(t) }

    // ---- Training data for a real model (tools/sign_training) ----
    private val _recording = MutableStateFlow(false)
    val recordingExample = _recording.asStateFlow()

    /**
     * Records one ~1 s example of [label] for the training CSV. The user starts signing, taps
     * Record, and keeps signing. Returns false (via [onResult]) if no hand was seen long enough.
     */
    fun recordExample(label: String, onResult: (Boolean) -> Unit) {
        if (_recording.value || label.isBlank()) return
        _recording.value = true
        viewModelScope.launch {
            signEngine.clearBuffer()
            val started = System.currentTimeMillis()
            while (signEngine.frameCount() < SignFeatures.WINDOW && System.currentTimeMillis() - started < 3_000) delay(50)
            val f = signEngine.sequenceFeatures()
            val ok = f != null && runCatching { dataset.add(label, f) }.isSuccess
            _datasetCounts.value = dataset.counts()
            _recording.value = false
            onResult(ok)
        }
    }

    fun clearDataset() { dataset.clear(); _datasetCounts.value = emptyMap() }

    override fun onCleared() {
        stopCaptions()
        stopSign()
        tts.stop()
        tts.shutdown()
        super.onCleared()
    }

    companion object {
        const val CHECK_MS = 250L
        const val STABLE_CHECKS = 3
    }
}
