@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearme.app.HearMeApp
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.UserPreferences
import com.hearme.app.domain.BuiltInSounds
import com.hearme.app.domain.PriorityEngine
import com.hearme.app.service.ListeningState
import com.hearme.app.service.ListeningStatus
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ErrorBanner
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.InfoCard
import com.hearme.app.ui.components.LevelMeter
import com.hearme.app.ui.components.SectionCard
import com.hearme.app.ui.components.StatusLine
import com.hearme.app.ui.theme.HM
import kotlinx.coroutines.launch

/**
 * "Sound check": shows live what the microphone and the model actually hear. This is how to
 * verify on a real phone that external sounds reach HearMe, and how to choose sensitivity from
 * evidence instead of guessing (see TESTING.md).
 */
@Composable
fun SoundCheckScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as HearMeApp
    val status by ListeningState.status.collectAsStateWithLifecycle()
    val level by ListeningState.level.collectAsStateWithLifecycle()
    val snap by ListeningState.snapshot.collectAsStateWithLifecycle()
    val mic by ListeningState.mic.collectAsStateWithLifecycle()
    val prefs by app.settings.prefs.collectAsStateWithLifecycle(initialValue = UserPreferences(onboardingDone = true))
    val scope = rememberCoroutineScope()
    val listening = status == ListeningStatus.On

    Column(Modifier.fillMaxSize()) {
        HMTopBar(stringResource(R.string.soundcheck_title), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.soundcheck_intro), style = MaterialTheme.typography.bodyLarge)
            if (!listening) {
                ErrorBanner(
                    stringResource(R.string.soundcheck_not_listening),
                    stringResource(R.string.soundcheck_start),
                    onAction = { if (MainActivity.hasMic(context)) MainActivity.startListening(context) },
                )
            }

            SectionCard(title = stringResource(R.string.soundcheck_mic), icon = Icons.Filled.Mic) {
                StatusLine(
                    if (listening) stringResource(R.string.soundcheck_level, level.toInt()) else stringResource(R.string.status_off),
                    if (listening) HM.Success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LevelMeter(level, color = if (level > -50f) HM.Success else HM.Medium)
                Text(stringResource(R.string.soundcheck_level_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.soundcheck_mic_setup, mic), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.set_boost), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.set_boost_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = prefs.boostQuietSounds, onCheckedChange = { v -> scope.launch { app.settings.setBoostQuietSounds(v) } })
                }
            }

            SectionCard(title = stringResource(R.string.soundcheck_model_hears), icon = Icons.Filled.Hearing) {
                if (snap.top.isEmpty()) {
                    Text(stringResource(R.string.soundcheck_waiting), style = MaterialTheme.typography.bodyMedium)
                }
                snap.top.forEach { (label, score) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("${(score * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    }
                    LevelMeter(-60f + 60f * score)
                }
                Text(stringResource(R.string.soundcheck_model_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SectionCard(title = stringResource(R.string.soundcheck_hearme_decides), icon = Icons.Filled.GraphicEq) {
                val winnerName = snap.winner?.let { k -> BuiltInSounds.byKey(k)?.let { stringResource(it.nameRes) } }
                StatusLine(
                    when {
                        winnerName != null -> stringResource(R.string.soundcheck_winner, winnerName)
                        snap.ambiguous -> stringResource(R.string.soundcheck_ambiguous)
                        else -> stringResource(R.string.soundcheck_none)
                    },
                    if (winnerName != null) HM.Success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val threshold = PriorityEngine.thresholdFor(
                    com.hearme.app.data.SoundProfile(builtinKey = "x", severities = emptyMap(), sensitivity = 0.5f),
                )
                BuiltInSounds.all.forEach { s ->
                    val v = snap.sounds[s.key] ?: 0f
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(s.nameRes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${(v * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                    }
                    LevelMeter(-60f + 60f * v, color = if (v >= threshold) HM.Success else MaterialTheme.colorScheme.primary)
                }
                Text(stringResource(R.string.soundcheck_threshold, (threshold * 100).toInt()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val missing = app.soundEngine.missingLabels()
                if (missing.isNotEmpty()) {
                    ErrorBanner(stringResource(R.string.soundcheck_missing_labels, missing.joinToString(", ")), null, {})
                }
            }
            InfoCard(stringResource(R.string.soundcheck_how_to_test), Icons.Filled.Hearing)
            if (listening) {
                BigButton(stringResource(R.string.action_stop), null, { MainActivity.stopListening(context) }, Modifier.width(200.dp))
            }
        }
    }
}
