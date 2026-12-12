package com.hearme.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.AlertEvent
import com.hearme.app.data.SettingsRepository
import com.hearme.app.data.UserPreferences
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity
import com.hearme.app.ui.alert.AlertActivity
import com.hearme.app.ui.severityArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Sends an alert through every channel its severity calls for (spec 6.4):
 * notification, vibration pattern and camera-light blinking (both in [AlertEffects]) and the
 * full-screen Alert screen. Alerts are never audio-only (DP1).
 */
class AlertDispatcher(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val nm = NotificationManagerCompat.from(context)
    /** Single vibration + light controller for the whole app. */
    val effects = AlertEffects(context, scope)

    /** Latest settings, kept in memory so effects start immediately (no disk read race). */
    @Volatile private var prefs = UserPreferences()

    init {
        scope.launch { settings.prefs.collect { prefs = it } }
    }

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        fun ch(id: String, name: Int, importance: Int, desc: Int) =
            NotificationChannel(id, context.getString(name), importance).apply {
                description = context.getString(desc)
                enableVibration(false) // we vibrate ourselves with severity patterns
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        manager.createNotificationChannels(
            listOf(
                ch(CH_CRITICAL, R.string.channel_critical, NotificationManager.IMPORTANCE_HIGH, R.string.channel_critical_desc)
                    .apply { setBypassDnd(true) },
                ch(CH_HIGH, R.string.channel_high, NotificationManager.IMPORTANCE_HIGH, R.string.channel_high_desc),
                ch(CH_MEDIUM, R.string.channel_medium, NotificationManager.IMPORTANCE_HIGH, R.string.channel_medium_desc),
                ch(CH_LISTENING, R.string.channel_listening, NotificationManager.IMPORTANCE_LOW, R.string.channel_listening_desc),
                ch(CH_PROBLEM, R.string.channel_problem, NotificationManager.IMPORTANCE_HIGH, R.string.channel_problem_desc),
            ),
        )
    }

    fun canUseFullScreen(): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    /** Main entry point from the service (and from "Test my alerts"). */
    fun dispatch(event: AlertEvent) {
        if (!event.severity.alerts) return // LOW / OFF: silent history entry only (DP6)
        startEffects(event.severity)
        postAlertNotification(event)
        val foreground = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (event.severity == Severity.CRITICAL && (foreground || !canUseFullScreen())) {
            // App visible: open the Alert screen directly. Otherwise the full-screen intent does it.
            runCatching { context.startActivity(AlertActivity.intent(context, event).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /**
     * "Test my alerts" (FR-08): exactly the same vibration and light as a real alert of that level,
     * so the user learns the real patterns. Not saved to history. Critical and High open the
     * Alert screen; its "I am aware" button stops the effects.
     */
    suspend fun test(severity: Severity, mode: Mode) {
        prefs = settings.current() // make sure a just-changed switch is respected
        val event = AlertEvent(
            id = -(1 + severity.ordinal).toLong(), soundId = -1,
            label = context.getString(R.string.test_alert_label, context.getString(com.hearme.app.ui.severityLabel(severity))),
            severity = severity, confidence = 1f, possible = false, mode = mode, isTest = true,
        )
        if (severity == Severity.CRITICAL || severity == Severity.HIGH) {
            startEffects(severity)
            runCatching { context.startActivity(AlertActivity.intent(context, event).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else {
            dispatch(event)
        }
    }

    /** Fire-and-forget version for click handlers. */
    fun testAsync(severity: Severity, mode: Mode) {
        scope.launch(kotlinx.coroutines.Dispatchers.Main) { test(severity, mode) }
    }

    fun title(event: AlertEvent): String =
        if (event.possible) context.getString(R.string.alert_possible, event.label) else event.label

    @SuppressLint("MissingPermission")
    private fun postAlertNotification(event: AlertEvent) {
        val channel = when (event.severity) {
            Severity.CRITICAL -> CH_CRITICAL
            Severity.HIGH -> CH_HIGH
            else -> CH_MEDIUM
        }
        val openAlert = PendingIntent.getActivity(
            context, event.id.toInt(), AlertActivity.intent(context, event),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val modeName = context.getString(modeLabelRes(event.mode))
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_tile)
            .setColor(severityArgb(event.severity))
            .setColorized(event.severity == Severity.CRITICAL)
            .setContentTitle(title(event).uppercase())
            .setContentText(context.getString(R.string.alert_detected_in_mode, modeName))
            .setCategory(if (event.severity == Severity.CRITICAL) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (event.severity == Severity.CRITICAL) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAlert)
            .setAutoCancel(event.severity != Severity.CRITICAL)
            .setOngoing(event.severity == Severity.CRITICAL) // DP13: critical stays until dismissed
            .addAction(0, context.getString(R.string.alert_aware), AlertActionReceiver.pending(context, AlertActionReceiver.ACTION_DISMISS, event))
            .addAction(0, context.getString(R.string.alert_mute_1h_short), AlertActionReceiver.pending(context, AlertActionReceiver.ACTION_MUTE, event))
        if (event.severity == Severity.MEDIUM) b.setTimeoutAfter(10_000)
        if ((event.severity == Severity.CRITICAL || event.severity == Severity.HIGH) && canUseFullScreen()) {
            b.setFullScreenIntent(openAlert, true) // full screen when locked; heads-up otherwise
        }
        runCatching { nm.notify(alertNotificationId(event), b.build()) }
    }

    fun cancelAlert(event: AlertEvent) {
        nm.cancel(alertNotificationId(event))
        stopEffects()
    }

    /** Vibration + light for [sev], respecting the Vibration and Camera light settings. */
    fun startEffects(sev: Severity) {
        effects.start(sev, vibrate = prefs.vibrationEnabled, flash = prefs.flashEnabled)
    }

    fun stopEffects() = effects.stop()

    // ---- Listening + problem notifications ----

    fun listeningNotification(status: ListeningStatus, mode: Mode): Notification {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = when (status) {
            is ListeningStatus.Paused ->
                if (status.byCaptions) context.getString(R.string.notif_paused_captions)
                else context.getString(R.string.notif_paused_until, formatTime(context, status.until))
            else -> context.getString(R.string.notif_listening_text, context.getString(modeLabelRes(mode)))
        }
        val b = NotificationCompat.Builder(context, CH_LISTENING)
            .setSmallIcon(R.drawable.ic_tile)
            .setColor(0xFF1B6E3C.toInt())
            .setContentTitle(context.getString(R.string.notif_listening_title))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (status is ListeningStatus.Paused && !status.byCaptions) {
            b.addAction(0, context.getString(R.string.action_resume), SoundMonitorService.pending(context, SoundMonitorService.ACTION_RESUME))
        } else if (status !is ListeningStatus.Paused) {
            b.addAction(0, context.getString(R.string.action_pause_1h), SoundMonitorService.pending(context, SoundMonitorService.ACTION_PAUSE_1H))
        }
        b.addAction(0, context.getString(R.string.action_stop), SoundMonitorService.pending(context, SoundMonitorService.ACTION_STOP))
        return b.build()
    }

    /** DP8: never fail silently. Persistent until listening works again. */
    @SuppressLint("MissingPermission")
    fun showProblem(reason: ListeningError) {
        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_START_LISTENING),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = context.getString(
            when (reason) {
                ListeningError.MIC_PERMISSION -> R.string.error_mic_permission
                ListeningError.MODEL_MISSING -> R.string.error_model_missing
                ListeningError.MIC_BUSY -> R.string.error_mic_busy
                ListeningError.STOPPED -> R.string.error_stopped
                ListeningError.MIC_SILENCED -> R.string.error_mic_silenced
            },
        )
        val n = NotificationCompat.Builder(context, CH_PROBLEM)
            .setSmallIcon(R.drawable.ic_tile)
            .setColor(0xFFB3261E.toInt())
            .setContentTitle(context.getString(R.string.notif_problem_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        runCatching { nm.notify(ID_PROBLEM, n) }
    }

    fun clearProblem() = nm.cancel(ID_PROBLEM)

    companion object {
        const val CH_CRITICAL = "alerts_critical"
        const val CH_HIGH = "alerts_high"
        const val CH_MEDIUM = "alerts_medium"
        const val CH_LISTENING = "listening"
        const val CH_PROBLEM = "problems"
        const val ID_LISTENING = 1
        const val ID_PROBLEM = 2

        fun alertNotificationId(e: AlertEvent) = 1000 + (e.id % 100_000).toInt()

        fun modeLabelRes(m: Mode) = when (m) {
            Mode.HOME -> R.string.mode_home
            Mode.ROAD -> R.string.mode_road
            Mode.CLASS -> R.string.mode_class
            Mode.HOSPITAL -> R.string.mode_hospital
        }

        fun formatTime(context: Context, t: Long): String =
            android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(t))
    }
}
