@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.hearme.app.ui.components.LevelMeter
import com.hearme.app.service.SosHelper
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hearme.app.HearMeApp
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.AlertEvent
import com.hearme.app.data.UserPreferences
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity
import com.hearme.app.service.AlertDispatcher
import com.hearme.app.service.ListeningError
import com.hearme.app.service.ListeningState
import com.hearme.app.service.ListeningStatus
import com.hearme.app.service.SoundMonitorService
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.BigOutlinedButton
import com.hearme.app.ui.components.ErrorBanner
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.ModeChips
import com.hearme.app.ui.components.SectionHeader
import com.hearme.app.ui.components.SeverityBadge
import com.hearme.app.ui.components.rememberHaptic
import com.hearme.app.ui.modeHint
import com.hearme.app.ui.modeLabel
import com.hearme.app.ui.severityColor
import com.hearme.app.ui.severityIcon
import com.hearme.app.ui.theme.HM
import com.hearme.app.ui.timeAgo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(private val app: HearMeApp) : ViewModel() {
    val prefs = app.settings.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences(onboardingDone = true))
    val status = ListeningState.status
    val recent = app.db.alerts().observeRecent(5).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val soundsOn = combine(app.db.sounds().observeAll(), app.settings.prefs) { list, p ->
        list.count { it.enabled && it.severityFor(p.mode) != Severity.OFF }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun setMode(m: Mode) = viewModelScope.launch { app.settings.setMode(m) }
}

@Composable
fun HomeScreen(
    onOpenTalk: (Int) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSounds: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSoundCheck: () -> Unit = {},
    onOpenContacts: () -> Unit = {},
) {
    val vm = appViewModel { HomeViewModel(it) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val soundsOn by vm.soundsOn.collectAsStateWithLifecycle()

    val permissions = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true) MainActivity.startListening(context)
    }
    val turnOn = {
        if (MainActivity.hasMic(context)) MainActivity.startListening(context) else launcher.launch(permissions)
    }

    Column(Modifier.fillMaxSize()) {
        HMTopBar(
            title = stringResource(R.string.app_name),
            actions = {
                TextButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.History, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.history_title))
                }
            },
        )
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val err = status as? ListeningStatus.Error
            if (err != null) {
                item {
                    ErrorBanner(
                        message = stringResource(errorText(err.reason)),
                        actionLabel = stringResource(if (err.reason == ListeningError.MIC_PERMISSION) R.string.action_open_settings else R.string.action_restart),
                        onAction = {
                            when (err.reason) {
                                ListeningError.MIC_PERMISSION -> openAppSettings(context)
                                ListeningError.MODEL_MISSING -> onOpenSoundCheck()
                                else -> turnOn()
                            }
                        },
                    )
                }
            }
            item {
                StatusCard(
                    status = status,
                    mode = prefs.mode,
                    soundsOn = soundsOn,
                    onToggle = { on -> if (on) turnOn() else MainActivity.stopListening(context) },
                    onPause = { SoundMonitorService.send(context, SoundMonitorService.ACTION_PAUSE_1H) },
                    onResume = { SoundMonitorService.send(context, SoundMonitorService.ACTION_RESUME) },
                )
            }
            if (status == ListeningStatus.On && !isIgnoringBattery(context)) {
                item {
                    BatteryHint(onFix = onOpenSettings)
                }
            }
            item {
                SectionHeader(stringResource(R.string.home_where_are_you))
                ModeChips(selected = prefs.mode, onSelect = vm::setMode)
                Text(
                    stringResource(modeHint(prefs.mode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
            }
            item {
                SectionHeader(stringResource(R.string.home_quick_actions))
                QuickActions(
                    listOf(
                        QuickAction(R.string.home_start_talking, Icons.Filled.RecordVoiceOver) { onOpenTalk(0) },
                        QuickAction(R.string.home_type_to_speak, Icons.Filled.Keyboard) { onOpenTalk(1) },
                        QuickAction(R.string.home_my_sounds, Icons.Filled.GraphicEq, onOpenSounds),
                        QuickAction(R.string.soundcheck_title, Icons.Filled.Equalizer, onOpenSoundCheck),
                        QuickAction(R.string.set_sos_now, Icons.Filled.Sms) {
                            scope.launch {
                                if (!SosHelper.open(context)) {
                                    android.widget.Toast.makeText(context, R.string.sos_no_contacts, android.widget.Toast.LENGTH_LONG).show()
                                    onOpenContacts()
                                }
                            }
                        },
                    ),
                )
            }
            item {
                SectionHeader(stringResource(R.string.home_recent_alerts)) {
                    if (recent.isNotEmpty()) {
                        TextButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.action_see_all))
                        }
                    }
                }
            }
            if (recent.isEmpty()) {
                item { EmptyAlerts(onTest = { (context.applicationContext as HearMeApp).dispatcher.testAsync(Severity.HIGH, prefs.mode) }, onSounds = onOpenSounds) }
            } else {
                items(recent, key = { it.id }) { AlertRow(it) }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatusCard(
    status: ListeningStatus,
    mode: Mode,
    soundsOn: Int,
    onToggle: (Boolean) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val on = status == ListeningStatus.On || status == ListeningStatus.Starting || status is ListeningStatus.Paused
    val (bg, fg) = when (status) {
        ListeningStatus.On -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ListeningStatus.Starting -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        is ListeningStatus.Paused -> HM.High to Color.White
        is ListeningStatus.Error -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ListeningStatus.Off -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurface
    }
    val title = when (status) {
        ListeningStatus.On -> stringResource(R.string.status_listening)
        ListeningStatus.Starting -> stringResource(R.string.status_starting)
        is ListeningStatus.Paused ->
            if (status.byCaptions) stringResource(R.string.status_paused_captions)
            else stringResource(R.string.status_paused_until, AlertDispatcher.formatTime(context, status.until))
        is ListeningStatus.Error -> stringResource(R.string.status_stopped)
        ListeningStatus.Off -> stringResource(R.string.status_off)
    }
    val stateText = stringResource(if (on) R.string.state_on else R.string.state_off)
    Card(
        colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HM.CardOutline),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when {
                        status is ListeningStatus.Paused -> Icons.Filled.PauseCircle
                        on -> Icons.Filled.Hearing
                        else -> Icons.Filled.NotificationsOff
                    },
                    contentDescription = null, modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.status_mode_sounds, stringResource(modeLabel(mode)), soundsOn),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Switch(
                    checked = on,
                    onCheckedChange = { haptic(); onToggle(it) },
                    modifier = Modifier.semantics {
                        contentDescription = context.getString(R.string.status_switch_cd)
                        stateDescription = stateText
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF0F4425),
                        checkedBorderColor = Color.White,
                    ),
                )
            }
            Spacer(Modifier.height(8.dp))
            if (status == ListeningStatus.On) {
                // Live proof that the microphone hears the room (not just "a switch is on").
                val level by ListeningState.level.collectAsStateWithLifecycle()
                val last by ListeningState.lastHeard.collectAsStateWithLifecycle()
                Text(stringResource(R.string.home_mic_level), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                LevelMeter(level, color = MaterialTheme.colorScheme.primary, track = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                if (last != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.home_last_alert, last.orEmpty()), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
            }
            Text(
                stringResource(
                    when {
                        status == ListeningStatus.Starting -> R.string.status_hint_starting
                        on -> R.string.status_hint_on
                        else -> R.string.status_hint_off
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (status == ListeningStatus.On) {
                OutlinedButton(
                    onClick = onPause,
                    modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = fg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, fg),
                ) {
                    Icon(Icons.Filled.PauseCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_pause_1h))
                }
            } else if (status is ListeningStatus.Paused && !status.byCaptions) {
                OutlinedButton(
                    onClick = onResume,
                    modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = fg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, fg),
                ) { Text(stringResource(R.string.action_resume_now)) }
            }
        }
    }
}

@Composable
fun AlertRow(e: AlertEvent, trailing: (@Composable () -> Unit)? = null) {
    val context = LocalContext.current
    val title = if (e.possible) stringResource(R.string.alert_possible, e.label) else e.label
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (e.severity == Severity.CRITICAL) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        border = androidx.compose.foundation.BorderStroke(1.dp, HM.CardOutline),
    ) {
        Row(Modifier.padding(12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(severityColor(e.severity), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(severityIcon(e.severity), contentDescription = null, tint = Color.White) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.alert_row_subtitle, timeAgo(e.timestamp), context.getString(modeLabel(e.mode))) +
                        if (e.userFeedback == "wrong") " · " + stringResource(R.string.feedback_marked_wrong) else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SeverityBadge(e.severity)
            trailing?.invoke()
        }
    }
}

@Composable
private fun EmptyAlerts(onTest: () -> Unit, onSounds: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HM.CardOutline),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.home_no_alerts), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTest, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_test_alert)) }
                OutlinedButton(onClick = onSounds, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_choose_sounds)) }
            }
        }
    }
}

@Composable
private fun BatteryHint(onFix: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HM.CardOutline),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.BatteryAlert, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.battery_hint), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onFix, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_fix)) }
        }
    }
}

fun errorText(r: ListeningError) = when (r) {
    ListeningError.MIC_PERMISSION -> R.string.error_mic_permission
    ListeningError.MODEL_MISSING -> R.string.error_model_missing
    ListeningError.MIC_BUSY -> R.string.error_mic_busy
    ListeningError.STOPPED -> R.string.error_stopped
    ListeningError.MIC_SILENCED -> R.string.error_mic_silenced
}

fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

fun isIgnoringBattery(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true


private class QuickAction(val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector, val onClick: () -> Unit)

/** Big labelled tiles, 3 per row on phones, more on wide screens (responsive). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun QuickActions(actions: List<QuickAction>) {
    val haptic = rememberHaptic()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = if (maxWidth > 600.dp) 6 else 3
        val gap = 10.dp
        val tileWidth = (maxWidth - gap * (perRow - 1)) / perRow
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            actions.forEach { a ->
                Card(
                    onClick = { haptic(); a.onClick() },
                    modifier = Modifier.width(tileWidth).heightIn(min = 96.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HM.CardOutline),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(a.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(a.label), style = MaterialTheme.typography.labelLarge,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}