@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.sounds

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hearme.app.HearMeApp
import com.hearme.app.R
import com.hearme.app.data.SoundProfile
import com.hearme.app.data.UserPreferences
import com.hearme.app.data.isCustom
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ErrorBanner
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.ModeChips
import com.hearme.app.ui.components.SeverityBadge
import com.hearme.app.ui.modeLabel
import com.hearme.app.ui.severityHint
import com.hearme.app.ui.severityLabel
import com.hearme.app.ui.soundName
import com.hearme.app.ui.timeAgo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SoundsViewModel(private val app: HearMeApp) : ViewModel() {
    val sounds = app.db.sounds().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val prefs = app.settings.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences(onboardingDone = true))

    fun update(p: SoundProfile) = viewModelScope.launch { app.db.sounds().update(p) }
    fun delete(p: SoundProfile) = viewModelScope.launch { app.db.sounds().delete(p) }
    fun restore(p: SoundProfile) = viewModelScope.launch { app.db.sounds().insert(p) }
    fun setMode(m: Mode) = viewModelScope.launch { app.settings.setMode(m) }
    fun test(s: Severity, mode: Mode) = app.dispatcher.testAsync(s, mode)
}

/** Sounds screen (spec 6.2 screen 5): per-sound switch, severity per mode, sensitivity, mute, add custom. */
@Composable
fun SoundsScreen(onAddSound: () -> Unit, onOpenSoundCheck: () -> Unit = {}) {
    val vm = appViewModel { SoundsViewModel(it) }
    val sounds by vm.sounds.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    // Users can edit any mode, not only the active one.
    var editMode by rememberSaveable { mutableStateOf<Mode?>(null) }
    val mode = editMode ?: prefs.mode
    var expanded by rememberSaveable { mutableLongStateOf(-1L) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMsg = stringResource(R.string.sounds_deleted)
    val undo = stringResource(R.string.action_undo)

    val criticalOff = sounds.filter { !it.isCustom() && it.builtinKey == "fire_alarm" }
        .any { !it.enabled || it.severityFor(mode) == Severity.OFF }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0.dp),
        topBar = { HMTopBar(stringResource(R.string.tab_sounds)) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                // Shortcut to the live check that shows what the microphone and model hear.
                Card(
                    onClick = onOpenSoundCheck,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, com.hearme.app.ui.theme.HM.CardOutline),
                ) {
                    Row(Modifier.padding(14.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Equalizer, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.soundcheck_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.sounds_check_hint), style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
            item {
                Text(stringResource(R.string.sounds_editing_mode), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ModeChips(selected = mode, onSelect = { editMode = it })
                if (mode != prefs.mode) {
                    TextButton(onClick = { vm.setMode(mode); editMode = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.sounds_use_this_mode_now, stringResource(modeLabel(mode))))
                    }
                } else {
                    Text(
                        stringResource(R.string.sounds_active_mode),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            if (criticalOff) {
                item {
                    // Error prevention (heuristic 5): warn when all critical sounds are off.
                    ErrorBanner(stringResource(R.string.sounds_warning_fire_off), null, {})
                }
            }
            items(sounds, key = { it.id }) { p ->
                SoundCard(
                    p = p, mode = mode, expanded = expanded == p.id,
                    onExpand = { expanded = if (expanded == p.id) -1L else p.id },
                    onChange = vm::update,
                    onDelete = {
                        vm.delete(p)
                        scope.launch {
                            if (snackbar.showSnackbar(deletedMsg, actionLabel = undo, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.restore(p)
                        }
                    },
                    onTest = { vm.test(p.severityFor(mode), mode) },
                )
            }
            item {
                Spacer(Modifier.height(4.dp))
                BigButton(stringResource(R.string.sounds_add_own), Icons.Filled.Add, onAddSound)
                Text(
                    stringResource(R.string.sounds_add_own_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundCard(
    p: SoundProfile,
    mode: Mode,
    expanded: Boolean,
    onExpand: () -> Unit,
    onChange: (SoundProfile) -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
) {
    val context = LocalContext.current
    val name = soundName(p)
    val sev = p.severityFor(mode)
    val muted = p.muteUntil > System.currentTimeMillis()
    val stateText = stringResource(if (p.enabled) R.string.state_on else R.string.state_off)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, com.hearme.app.ui.theme.HM.CardOutline),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onExpand, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SeverityBadge(if (p.enabled) sev else Severity.OFF, custom = p.isCustom() && sev != Severity.OFF)
                                if (muted) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.sounds_muted), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = stringResource(if (expanded) R.string.action_less else R.string.action_more_options),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = p.enabled,
                    onCheckedChange = { onChange(p.copy(enabled = it)) },
                    modifier = Modifier.semantics {
                        contentDescription = context.getString(R.string.sounds_switch_cd, name)
                        stateDescription = stateText
                    },
                )
            }
            if (expanded) {
                Text(stringResource(R.string.sounds_how_strong, stringResource(modeLabel(mode))), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Severity.pickable.forEach { s ->
                        FilterChip(
                            selected = sev == s,
                            onClick = { onChange(p.copy(severities = p.severities + (mode to s))) },
                            label = { Text(stringResource(severityLabel(s))) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                Text(stringResource(severityHint(sev)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.sounds_sensitivity), style = MaterialTheme.typography.bodyLarge)
                var slider by remember(p.id) { mutableStateOf(p.sensitivity) }
                Slider(
                    value = slider,
                    onValueChange = { slider = it },
                    onValueChangeFinished = { onChange(p.copy(sensitivity = slider)) },
                    modifier = Modifier.semantics { contentDescription = context.getString(R.string.sounds_sensitivity) },
                )
                Row {
                    Text(stringResource(R.string.sounds_sens_low), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.sounds_sens_high), style = MaterialTheme.typography.labelMedium)
                }

                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onChange(p.copy(muteUntil = if (muted) 0 else System.currentTimeMillis() + 60 * 60_000L)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(if (muted) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (muted) R.string.sounds_unmute else R.string.alert_mute_1h))
                    }
                    OutlinedButton(onClick = onTest, modifier = Modifier.heightIn(min = 48.dp), enabled = sev.alerts) {
                        Text(stringResource(R.string.sounds_feel_alert))
                    }
                    if (p.isCustom()) {
                        OutlinedButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete))
                        }
                    }
                }
                if (muted) {
                    Text(
                        stringResource(R.string.sounds_muted_until, timeAgo(p.muteUntil)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
