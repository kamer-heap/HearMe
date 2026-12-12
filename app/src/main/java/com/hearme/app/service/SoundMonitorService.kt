package com.hearme.app.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.hearme.app.HearMeApp
import com.hearme.app.data.AlertEvent
import com.hearme.app.data.SoundProfile
import com.hearme.app.data.UserPreferences
import com.hearme.app.data.isCustom
import com.hearme.app.domain.BuiltInSounds
import com.hearme.app.domain.PriorityEngine
import com.hearme.app.domain.Severity
import com.hearme.app.domain.SoundDetector
import com.hearme.app.ml.MicSilencedException
import com.hearme.app.ml.ModelMissingException
import com.hearme.app.ml.SoundFrame
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Foreground service of type microphone (spec 8.1). Shows a permanent "HearMe is listening"
 * notification. If it stops for any reason the user did not choose, it posts a persistent
 * "Listening stopped. Tap to restart" notification (DP8).
 *
 * 1.1 changes:
 *  - "Listening" is only shown after the model has analysed real microphone audio. If nothing
 *    arrives within [START_TIMEOUT_MS], the user is told the microphone is not working.
 *  - Microphone busy / silenced by Android: the service reports it and retries by itself
 *    (every 15 s, then every 60 s) while the user still wants listening.
 *  - Decisions use [SoundDetector] (one winner per moment) before [PriorityEngine].
 *  - After an alert, other alerts of the same or lower level are held back for 5 s, so one event
 *    (for example a siren with horns) does not produce a burst of alerts.
 *  - Vibration and light are always released when monitoring stops.
 */
class SoundMonitorService : LifecycleService() {
    private val app get() = application as HearMeApp
    private var engineJob: Job? = null
    private var resumeJob: Job? = null
    private var retryJob: Job? = null
    private var watchdogJob: Job? = null
    private var stoppedByUser = false
    private var retryCount = 0
    private val priority = PriorityEngine()
    private val detector = SoundDetector()
    private lateinit var profiles: StateFlow<List<SoundProfile>>
    private lateinit var prefs: StateFlow<UserPreferences>
    private var lastAlertAt = 0L
    private var lastAlertRank = 0

    override fun onCreate() {
        super.onCreate()
        profiles = app.db.sounds().observeAll().stateIn(lifecycleScope, SharingStarted.Eagerly, emptyList())
        prefs = app.settings.prefs.stateIn(lifecycleScope, SharingStarted.Eagerly, UserPreferences(onboardingDone = true))
        lifecycleScope.launch { prefs.distinctUntilChangedBy { it.mode }.collect { refreshNotification() } }
        // Turning "boost quiet sounds" on/off restarts analysis with the new setting.
        lifecycleScope.launch {
            var last: Boolean? = null
            prefs.collect { p ->
                if (last != null && last != p.boostQuietSounds && engineJob?.isActive == true) {
                    stopEngine(); startEngine()
                }
                last = p.boostQuietSounds
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!goForeground()) {
            stoppedByUser = true // the problem is already reported
            stopSelf()
            return START_NOT_STICKY
        }
        stoppedByUser = false
        when (intent?.action) {
            ACTION_STOP -> { stopByUser(); return START_NOT_STICKY }
            ACTION_PAUSE_1H -> pauseFor(60 * 60_000L)
            ACTION_PAUSE_CAPTURE -> { stopEngine(); set(ListeningStatus.Paused(0, byCaptions = true)) }
            ACTION_RESUME, ACTION_RESUME_CAPTURE -> resume()
            else -> { // ACTION_START, or restarted by the system (intent == null)
                lifecycleScope.launch {
                    val until = app.settings.current().pausedUntil
                    if (until > System.currentTimeMillis()) pauseUntil(until) else startEngine()
                }
            }
        }
        return START_STICKY
    }

    private fun goForeground(): Boolean {
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            fail(ListeningError.MIC_PERMISSION, retry = false)
            return false
        }
        return try {
            ServiceCompat.startForeground(
                this, AlertDispatcher.ID_LISTENING,
                app.dispatcher.listeningNotification(ListeningState.status.value, currentMode()),
                if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
            )
            true
        } catch (e: Exception) {
            // Android 14+ refuses to start a microphone service from the background
            // (for example after the system restarted us). Tell the user instead of failing silently.
            fail(ListeningError.STOPPED, retry = false)
            false
        }
    }

    private fun currentMode() = if (::prefs.isInitialized) prefs.value.mode else com.hearme.app.domain.Mode.HOME

    /** Starts the microphone + model. Never starts a second session. */
    private fun startEngine() {
        if (engineJob?.isActive == true) return
        resumeJob?.cancel()
        retryJob?.cancel()
        set(ListeningStatus.Starting)
        priority.reset()
        detector.reset()
        app.soundEngine.resetBackground()
        val boost = prefs.value.boostQuietSounds
        engineJob = lifecycleScope.launch {
            app.soundEngine.frames(boost) { db -> ListeningState.level(db) }
                .catch { e ->
                    fail(
                        when (e) {
                            is ModelMissingException -> ListeningError.MODEL_MISSING
                            is SecurityException -> ListeningError.MIC_PERMISSION
                            is MicSilencedException -> ListeningError.MIC_SILENCED
                            else -> ListeningError.MIC_BUSY
                        },
                        // Missing model / permission need the user; microphone problems are retried.
                        retry = e !is ModelMissingException && e !is SecurityException,
                    )
                }
                .collect { frame ->
                    if (ListeningState.status.value != ListeningStatus.On) {
                        set(ListeningStatus.On) // a real audio window was analysed: now it is true
                        ListeningState.mic(app.soundEngine.micDescription)
                        app.dispatcher.clearProblem()
                        retryCount = 0
                    }
                    handleFrame(frame)
                }
        }
        watchdogJob?.cancel()
        watchdogJob = lifecycleScope.launch {
            delay(START_TIMEOUT_MS)
            if (ListeningState.status.value == ListeningStatus.Starting) {
                stopEngine()
                fail(ListeningError.MIC_BUSY, retry = true)
            }
        }
    }

    private suspend fun handleFrame(frame: SoundFrame) {
        val list = profiles.value
        val result = detector.process(frame.scores)
        ListeningState.snapshot(
            HeardSnapshot(result.top, result.smoothed, result.winner, result.ambiguous, System.currentTimeMillis()),
        )

        // Built-in sounds: only the detector's winner gets a score. Custom sounds: fingerprint match.
        val scores = HashMap<Long, Float>()
        for (p in list) {
            if (p.isCustom()) continue
            scores[p.id] = if (p.builtinKey == result.winner) result.winnerScore else 0f
        }
        scores.putAll(app.soundEngine.scoreCustom(frame, list))

        val decisions = priority.evaluate(scores, list, prefs.value.mode)
        if (decisions.isEmpty()) {
            if (result.winner == null) app.soundEngine.updateBackground(frame.vector)
            return
        }
        val now = System.currentTimeMillis()
        val d = decisions.first() // highest severity only
        if (now - lastAlertAt < BURST_MS && d.severity.rank <= lastAlertRank) return
        lastAlertAt = now
        lastAlertRank = d.severity.rank

        val label = nameOf(d.profile)
        ListeningState.heard(label)
        var event = AlertEvent(
            soundId = d.profile.id, label = label, severity = d.severity,
            confidence = d.confidence, possible = d.possible, mode = prefs.value.mode,
        )
        event = event.copy(id = app.db.alerts().insert(event))
        if (d.severity != Severity.LOW) app.dispatcher.dispatch(event)
    }

    private fun nameOf(p: SoundProfile): String =
        if (p.isCustom()) p.customName.orEmpty()
        else BuiltInSounds.byKey(p.builtinKey)?.let { getString(it.nameRes) } ?: p.builtinKey.orEmpty()

    private fun stopEngine() {
        watchdogJob?.cancel()
        engineJob?.cancel()
        engineJob = null
    }

    private fun pauseFor(ms: Long) = pauseUntil(System.currentTimeMillis() + ms)

    private fun pauseUntil(until: Long) {
        stopEngine()
        retryJob?.cancel()
        lifecycleScope.launch { app.settings.setPausedUntil(until) }
        set(ListeningStatus.Paused(until))
        resumeJob?.cancel()
        resumeJob = lifecycleScope.launch {
            delay((until - System.currentTimeMillis()).coerceAtLeast(0))
            resume()
        }
    }

    private fun resume() {
        lifecycleScope.launch { app.settings.setPausedUntil(0) }
        startEngine()
    }

    private fun stopByUser() {
        stoppedByUser = true
        stopEngine()
        resumeJob?.cancel()
        retryJob?.cancel()
        app.dispatcher.stopEffects()
        lifecycleScope.launch {
            app.settings.setListeningWanted(false)
            app.settings.setPausedUntil(0)
        }
        set(ListeningStatus.Off)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Reports the problem (DP8). Microphone problems are retried automatically. */
    private fun fail(reason: ListeningError, retry: Boolean) {
        stopEngine()
        set(ListeningStatus.Error(reason))
        app.dispatcher.showProblem(reason)
        if (retry) {
            retryJob?.cancel()
            retryJob = lifecycleScope.launch {
                delay(if (retryCount < 4) 15_000L else 60_000L)
                retryCount++
                if (!stoppedByUser && app.settings.current().listeningWanted) startEngine()
            }
        }
    }

    private fun set(s: ListeningStatus) {
        ListeningState.set(s)
        refreshNotification()
    }

    private fun refreshNotification() {
        val st = ListeningState.status.value
        if (st is ListeningStatus.Error || st == ListeningStatus.Off) return
        runCatching {
            NotificationManagerCompat.from(this).notify(
                AlertDispatcher.ID_LISTENING,
                app.dispatcher.listeningNotification(st, currentMode()),
            )
        }
    }

    override fun onDestroy() {
        stopEngine()
        retryJob?.cancel()
        if (!stoppedByUser && ListeningState.status.value !is ListeningStatus.Error) {
            // Killed by battery saver, the system or a crash: say so (DP8).
            ListeningState.set(ListeningStatus.Error(ListeningError.STOPPED))
            app.dispatcher.showProblem(ListeningError.STOPPED)
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.hearme.START"
        const val ACTION_STOP = "com.hearme.STOP"
        const val ACTION_PAUSE_1H = "com.hearme.PAUSE_1H"
        const val ACTION_RESUME = "com.hearme.RESUME"
        const val ACTION_PAUSE_CAPTURE = "com.hearme.PAUSE_CAPTURE"
        const val ACTION_RESUME_CAPTURE = "com.hearme.RESUME_CAPTURE"
        private const val START_TIMEOUT_MS = 8_000L
        private const val BURST_MS = 5_000L

        /** Must be called while the app is visible (Android 14+ microphone FGS rules). */
        fun send(context: Context, action: String) {
            val i = Intent(context, SoundMonitorService::class.java).setAction(action)
            runCatching {
                if (action == ACTION_STOP || action == ACTION_PAUSE_CAPTURE || action == ACTION_RESUME_CAPTURE) {
                    if (ListeningState.status.value == ListeningStatus.Off) return
                }
                ContextCompat.startForegroundService(context, i)
            }
        }

        fun pending(context: Context, action: String): PendingIntent =
            PendingIntent.getService(
                context, action.hashCode(),
                Intent(context, SoundMonitorService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
