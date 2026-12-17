@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hearme.app.HearMeApp
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.UserPreferences
import com.hearme.app.domain.Severity
import com.hearme.app.domain.ThemeChoice
import com.hearme.app.service.SosHelper
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ConfirmDialog
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.SectionCard
import com.hearme.app.ui.components.SectionHeader
import com.hearme.app.ui.home.isIgnoringBattery
import com.hearme.app.ui.severityColor
import com.hearme.app.ui.severityLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(val app: HearMeApp) : ViewModel() {
    val prefs = app.settings.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences(onboardingDone = true))
    val contacts = app.db.contacts().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val s get() = app.settings

    fun setTextScale(v: Float) = viewModelScope.launch { s.setTextScale(v) }
    fun setTheme(v: ThemeChoice) = viewModelScope.launch { s.setTheme(v) }
    fun setVibration(v: Boolean) = viewModelScope.launch { s.setVibration(v) }
    fun setFlash(v: Boolean) = viewModelScope.launch { s.setFlash(v) }
    fun setBoost(v: Boolean) = viewModelScope.launch { s.setBoostQuietSounds(v) }
    fun setCloud(v: Boolean) = viewModelScope.launch { s.setCloudCaptions(v) }
    fun setAutoDelete(v: Int) = viewModelScope.launch { s.setAutoDeleteDays(v) }
    fun replayOnboarding() = viewModelScope.launch { s.setOnboardingDone(false) }
    fun test(sev: Severity) = app.dispatcher.testAsync(sev, prefs.value.mode)

    /** "Delete all data" (DP9, spec 4.5): history, custom sounds, contacts (and any signs stored by v1.x). Settings reset too. */
    fun deleteAll(context: android.content.Context) = viewModelScope.launch {
        MainActivity.stopListening(context)
        app.db.alerts().deleteAll()
        app.db.messages().deleteAll()
        app.db.sounds().deleteCustom()
        app.db.signs().deleteAll()
        app.db.contacts().deleteAll()
        s.clearAll()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(
    onOpenContacts: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSoundCheck: () -> Unit = {},
) {
    val vm = appViewModel { SettingsViewModel(it) }
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmCloud by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        HMTopBar(stringResource(R.string.tab_settings))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---------------- Language and reading
            SectionCard(stringResource(R.string.set_language_reading), Icons.Filled.Language) {
                val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifEmpty { java.util.Locale.getDefault().language }
                val langs = listOf("en" to "English", "ur" to "اردو")
                Text(stringResource(R.string.onb_pref_language), style = MaterialTheme.typography.bodyLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    langs.forEachIndexed { i, (tag, label) ->
                        SegmentedButton(
                            selected = currentLang.startsWith(tag),
                            onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) },
                            shape = SegmentedButtonDefaults.itemShape(i, langs.size),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(label) }
                    }
                }
                var scale by remember(prefs.textScale) { mutableFloatStateOf(prefs.textScale) }
                Text(stringResource(R.string.set_text_size, (scale * 100).toInt()), style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = scale, onValueChange = { scale = it }, onValueChangeFinished = { vm.setTextScale(scale) },
                    valueRange = 0.85f..2f, steps = 22,
                    modifier = Modifier.semantics { contentDescription = context.getString(R.string.set_text_size_cd) },
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, com.hearme.app.ui.theme.HM.CardOutline),
                ) {
                    Text(
                        stringResource(R.string.set_text_preview),
                        fontSize = (16 * scale / prefs.textScale).sp, // live preview before release
                        modifier = Modifier.padding(14.dp),
                    )
                }
                Text(stringResource(R.string.set_theme), style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeChoice.SYSTEM to R.string.theme_system, ThemeChoice.LIGHT to R.string.theme_light,
                        ThemeChoice.DARK to R.string.theme_dark, ThemeChoice.HIGH_CONTRAST to R.string.theme_high_contrast,
                    ).forEach { (t, label) ->
                        FilterChip(selected = prefs.theme == t, onClick = { vm.setTheme(t) }, label = { Text(stringResource(label)) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }

            // ---------------- Alerts
            SectionCard(stringResource(R.string.set_alert_style), Icons.Filled.Vibration) {
                val effects = vm.app.dispatcher.effects
                SwitchRow(
                    Icons.Filled.Vibration, stringResource(R.string.set_vibration),
                    stringResource(if (effects.hasVibrator) R.string.set_vibration_hint else R.string.set_no_vibrator),
                    prefs.vibrationEnabled, vm::setVibration,
                )
                SwitchRow(
                    Icons.Filled.FlashOn, stringResource(R.string.set_flash),
                    stringResource(if (effects.hasFlash) R.string.set_flash_hint else R.string.set_no_flash),
                    prefs.flashEnabled, vm::setFlash,
                )
                Text(stringResource(R.string.set_test_alerts), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.set_test_alerts_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TestAlertButtons(onTest = vm::test)
                if (!vm.app.dispatcher.canUseFullScreen() && Build.VERSION.SDK_INT >= 34) {
                    LinkRow(Icons.Filled.Fullscreen, stringResource(R.string.set_fullscreen), stringResource(R.string.set_fullscreen_hint)) {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
                    }
                }
            }

            // ---------------- Sound detection
            SectionCard(stringResource(R.string.set_detection), Icons.Filled.Equalizer) {
                LinkRow(Icons.Filled.Equalizer, stringResource(R.string.soundcheck_title), stringResource(R.string.sounds_check_hint), onOpenSoundCheck)
                SwitchRow(Icons.Filled.Hearing, stringResource(R.string.set_boost), stringResource(R.string.set_boost_hint), prefs.boostQuietSounds, vm::setBoost)
                LinkRow(
                    Icons.Filled.BatteryChargingFull, stringResource(R.string.set_battery),
                    stringResource(if (isIgnoringBattery(context)) R.string.set_battery_ok else R.string.set_battery_hint),
                ) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                    }.onFailure { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            }

            // ---------------- Emergency
            SectionCard(stringResource(R.string.set_emergency), Icons.Filled.Sms) {
                LinkRow(Icons.Filled.Contacts, stringResource(R.string.contacts_title), stringResource(R.string.set_contacts_count, contacts.size), onOpenContacts)
                BigButton(
                    stringResource(R.string.set_sos_now), Icons.Filled.Sms,
                    onClick = {
                        scope.launch {
                            if (!SosHelper.open(context)) {
                                Toast.makeText(context, R.string.sos_no_contacts, Toast.LENGTH_LONG).show()
                                onOpenContacts()
                            }
                        }
                    },
                    container = severityColor(Severity.CRITICAL), content = androidx.compose.ui.graphics.Color.White,
                )
                Text(stringResource(R.string.set_sos_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ---------------- Privacy
            SectionCard(stringResource(R.string.set_privacy), Icons.Filled.Cloud) {
                SwitchRow(
                    Icons.Filled.Cloud, stringResource(R.string.set_cloud), stringResource(R.string.set_cloud_hint), prefs.cloudCaptionsEnabled,
                ) { on -> if (on) confirmCloud = true else vm.setCloud(false) }
                Text(stringResource(R.string.set_auto_delete), style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 30, 90, 0).forEach { d ->
                        FilterChip(
                            selected = prefs.autoDeleteDays == d, onClick = { vm.setAutoDelete(d) },
                            label = { Text(if (d == 0) stringResource(R.string.set_auto_delete_never) else stringResource(R.string.set_days, d)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                LinkRow(Icons.Filled.History, stringResource(R.string.history_title), stringResource(R.string.set_history_hint), onOpenHistory)
                Text(stringResource(R.string.set_privacy_summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(50)) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.set_delete_all), color = MaterialTheme.colorScheme.error)
                }
            }

            // ---------------- Help and about
            SectionCard(stringResource(R.string.set_help_about), Icons.Filled.Info) {
                LinkRow(Icons.AutoMirrored.Filled.HelpOutline, stringResource(R.string.help_title), stringResource(R.string.set_help_hint), onOpenHelp)
                LinkRow(Icons.Filled.Replay, stringResource(R.string.set_replay_intro), stringResource(R.string.set_replay_intro_hint)) { vm.replayOnboarding() }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, com.hearme.app.ui.theme.HM.CardOutline),
                ) {
                    Row(Modifier.padding(14.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.safety_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.safety_statement), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.set_delete_all_title),
            text = stringResource(R.string.set_delete_all_text),
            confirmLabel = stringResource(R.string.set_delete_all_confirm),
            destructive = true,
            onConfirm = { vm.deleteAll(context); confirmDelete = false },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmCloud) {
        // Separate consent before any cloud use (DP16).
        ConfirmDialog(
            title = stringResource(R.string.set_cloud_consent_title),
            text = stringResource(R.string.set_cloud_consent_text),
            confirmLabel = stringResource(R.string.set_cloud_consent_yes),
            onConfirm = { vm.setCloud(true); confirmCloud = false },
            onDismiss = { confirmCloud = false },
        )
    }
}

@Composable
fun TestAlertButtons(onTest: (Severity) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Severity.CRITICAL, Severity.HIGH, Severity.MEDIUM).forEach { s ->
            BigButton(
                stringResource(severityLabel(s)), null, { onTest(s) }, Modifier.weight(1f),
                container = severityColor(s), content = androidx.compose.ui.graphics.Color.White,
            )
        }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // Whole row toggles (bigger target), announced as a switch to TalkBack.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun LinkRow(icon: ImageVector, title: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}
