@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.alert

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.hearme.app.HearMeApp
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.AlertEvent
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity
import com.hearme.app.service.AlertActionReceiver
import com.hearme.app.service.SosHelper
import com.hearme.app.ui.Routes
import com.hearme.app.ui.components.rememberHaptic
import com.hearme.app.ui.modeLabel
import com.hearme.app.ui.severityColor
import com.hearme.app.ui.severityIcon
import com.hearme.app.ui.severityLabel
import com.hearme.app.ui.theme.HearMeTheme
import com.hearme.app.ui.timeAgo
import kotlinx.coroutines.launch

/**
 * Full-screen alert (spec 6.2 screen 2). Opened by the background service, not by navigation.
 * Redundant encoding: colour + big icon + text + vibration pattern (DP2). Stays until the user
 * acts (DP13). Shows over the lock screen.
 */
class AlertActivity : AppCompatActivity() {
    private val app get() = application as HearMeApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render(eventFrom(intent))
        // Back is allowed and counts as "I am aware".
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWith(eventFrom(intent))
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(eventFrom(intent))
    }

    private fun render(event: AlertEvent) {
        setContent {
            HearMeTheme {
                AlertScreen(
                    event = event,
                    title = app.dispatcher.title(event),
                    onDismiss = { finishWith(event) },
                    onMute = {
                        lifecycleScope.launch {
                            AlertActionReceiver.muteSound(app, event.soundId)
                            Toast.makeText(this@AlertActivity, R.string.toast_muted_1h, Toast.LENGTH_LONG).show()
                            finishWith(event)
                        }
                    },
                    onSos = {
                        lifecycleScope.launch {
                            app.dispatcher.stopEffects()
                            val ok = SosHelper.open(this@AlertActivity, event.label)
                            if (!ok) {
                                Toast.makeText(this@AlertActivity, R.string.sos_no_contacts, Toast.LENGTH_LONG).show()
                                startActivity(
                                    Intent(this@AlertActivity, MainActivity::class.java)
                                        .putExtra(MainActivity.EXTRA_ROUTE, Routes.CONTACTS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                    },
                    onWrong = {
                        lifecycleScope.launch {
                            if (event.id > 0) app.db.alerts().get(event.id)?.let {
                                app.db.alerts().update(it.copy(userFeedback = "wrong", dismissedAt = System.currentTimeMillis()))
                            }
                            Toast.makeText(this@AlertActivity, R.string.toast_feedback_saved, Toast.LENGTH_LONG).show()
                            app.dispatcher.cancelAlert(event)
                            finish()
                        }
                    },
                )
            }
        }
    }

    private fun finishWith(event: AlertEvent) {
        app.dispatcher.cancelAlert(event)
        lifecycleScope.launch {
            AlertActionReceiver.markDismissed(app, event.id)
            finish()
        }
    }


    private fun eventFrom(i: Intent) = AlertEvent(
        id = i.getLongExtra(X_ID, 0),
        soundId = i.getLongExtra(X_SOUND, -1),
        label = i.getStringExtra(X_LABEL).orEmpty(),
        severity = runCatching { Severity.valueOf(i.getStringExtra(X_SEV)!!) }.getOrDefault(Severity.HIGH),
        confidence = i.getFloatExtra(X_CONF, 1f),
        possible = i.getBooleanExtra(X_POSSIBLE, false),
        mode = runCatching { Mode.valueOf(i.getStringExtra(X_MODE)!!) }.getOrDefault(Mode.HOME),
        timestamp = i.getLongExtra(X_TIME, System.currentTimeMillis()),
        isTest = i.getBooleanExtra(X_TEST, false),
    )

    companion object {
        private const val X_ID = "id"; private const val X_SOUND = "sound"; private const val X_LABEL = "label"
        private const val X_SEV = "sev"; private const val X_CONF = "conf"; private const val X_POSSIBLE = "possible"
        private const val X_MODE = "mode"; private const val X_TIME = "time"; private const val X_TEST = "test"

        fun intent(context: Context, e: AlertEvent): Intent =
            Intent(context, AlertActivity::class.java)
                .putExtra(X_ID, e.id).putExtra(X_SOUND, e.soundId).putExtra(X_LABEL, e.label)
                .putExtra(X_SEV, e.severity.name).putExtra(X_CONF, e.confidence).putExtra(X_POSSIBLE, e.possible)
                .putExtra(X_MODE, e.mode.name).putExtra(X_TIME, e.timestamp).putExtra(X_TEST, e.isTest)
    }
}

@Composable
fun AlertScreen(
    event: AlertEvent,
    title: String,
    onDismiss: () -> Unit,
    onMute: () -> Unit,
    onSos: () -> Unit,
    onWrong: () -> Unit,
) {
    val haptic = rememberHaptic()
    val bg = severityColor(event.severity)
    val fg = Color.White
    // Gentle pulse of the icon (about 1 per second), well under the 3 flashes/s limit (DP5).
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "a",
    )
    Surface(Modifier.fillMaxSize(), color = bg, contentColor = fg) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (event.isTest) {
                Text(
                    stringResource(R.string.alert_test_banner),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
            Text(stringResource(R.string.alert_sound_alert), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Icon(
                severityIcon(event.severity), contentDescription = null,
                modifier = Modifier.size(112.dp).alpha(if (event.severity == Severity.CRITICAL) pulse else 1f),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(severityLabel(event.severity)).uppercase() + " · " +
                    stringResource(R.string.alert_detected_ago, timeAgo(event.timestamp), stringResource(modeLabel(event.mode))),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            )
            Text(
                stringResource(
                    R.string.alert_confidence,
                    stringResource(if (event.possible) R.string.confidence_low else R.string.confidence_high),
                ),
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(32.dp))

            Button(
                onClick = { haptic(); onDismiss() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = bg),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.alert_aware_dismiss), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { haptic(); onSos() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, fg),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = fg),
            ) {
                Icon(Icons.Filled.Sms, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.alert_send_sos), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onMute,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, fg),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = fg),
                enabled = !event.isTest,
            ) {
                Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.alert_mute_1h), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
            if (!event.isTest) {
                TextButton(onClick = onWrong, modifier = Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.textButtonColors(contentColor = fg)) {
                    Icon(Icons.Filled.ThumbDown, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.alert_wrong))
                }
            }
        }
    }
}
