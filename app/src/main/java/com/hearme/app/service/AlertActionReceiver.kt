package com.hearme.app.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.hearme.app.HearMeApp
import com.hearme.app.R
import com.hearme.app.data.AlertEvent
import kotlinx.coroutines.launch

/** "I am aware" and "Mute 1 h" buttons on the alert notification. */
class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as HearMeApp
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1)
        val soundId = intent.getLongExtra(EXTRA_SOUND_ID, -1)
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 0)
        val pending = goAsync()
        app.dispatcher.stopEffects()
        androidx.core.app.NotificationManagerCompat.from(context).cancel(notifId)
        app.appScope.launch {
            try {
                when (intent.action) {
                    ACTION_DISMISS -> markDismissed(app, eventId)
                    ACTION_MUTE -> {
                        markDismissed(app, eventId)
                        muteSound(app, soundId)
                        android.os.Handler(context.mainLooper).post {
                            Toast.makeText(context, R.string.toast_muted_1h, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DISMISS = "com.hearme.ALERT_DISMISS"
        const val ACTION_MUTE = "com.hearme.ALERT_MUTE"
        private const val EXTRA_EVENT_ID = "event_id"
        private const val EXTRA_SOUND_ID = "sound_id"
        private const val EXTRA_NOTIF_ID = "notif_id"

        fun pending(context: Context, action: String, e: AlertEvent): PendingIntent {
            val i = Intent(context, AlertActionReceiver::class.java).setAction(action)
                .putExtra(EXTRA_EVENT_ID, e.id)
                .putExtra(EXTRA_SOUND_ID, e.soundId)
                .putExtra(EXTRA_NOTIF_ID, AlertDispatcher.alertNotificationId(e))
            return PendingIntent.getBroadcast(
                context, (action.hashCode() * 31 + e.id).toInt(), i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        suspend fun markDismissed(app: HearMeApp, eventId: Long) {
            if (eventId <= 0) return
            app.db.alerts().get(eventId)?.let { app.db.alerts().update(it.copy(dismissedAt = System.currentTimeMillis())) }
        }

        suspend fun muteSound(app: HearMeApp, soundId: Long) {
            if (soundId <= 0) return
            app.db.sounds().get(soundId)?.let {
                app.db.sounds().update(it.copy(muteUntil = System.currentTimeMillis() + 60 * 60_000L))
            }
        }
    }
}
