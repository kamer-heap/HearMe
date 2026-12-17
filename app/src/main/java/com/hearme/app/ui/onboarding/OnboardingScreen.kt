@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearme.app.HearMeApp
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.UserPreferences
import com.hearme.app.domain.Mode
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.BigOutlinedButton
import com.hearme.app.ui.components.ModeChips
import com.hearme.app.ui.modeHint
import com.hearme.app.ui.settings.TestAlertButtons
import com.hearme.app.ui.theme.HM
import com.hearme.app.service.SosHelper
import kotlinx.coroutines.launch

/**
 * First launch (spec 5.1): Welcome + safety > Permissions (explained first) >
 * Preferences (language, text size with live preview, starting mode) > Location > Test my alerts.
 */
@Composable
fun OnboardingScreen(onFinished: (startListening: Boolean) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as HearMeApp
    val prefs by app.settings.prefs.collectAsStateWithLifecycle(initialValue = UserPreferences())
    var step by rememberSaveable { mutableIntStateOf(0) }
    val total = 5

    val finish = { start: Boolean ->
        app.appScope.launch { app.settings.setOnboardingDone(true) }
        onFinished(start)
    }
    BackHandler(enabled = step > 0) { step-- }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.onb_step, step + 1, total), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                if (step in 1..3) {
                    TextButton(onClick = { step = 4 }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_skip)) }
                }
            }
            LinearProgressIndicator(progress = { (step + 1) / total.toFloat() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (step) {
                    0 -> Welcome()
                    1 -> Permissions(onDone = { step = 2 })
                    2 -> Preferences(prefs, app)
                    3 -> LocationPermission()
                    else -> TestAlerts(app, prefs.mode)
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- }, modifier = Modifier.weight(1f).heightIn(min = 56.dp), shape = RoundedCornerShape(50),
                    ) { Text(stringResource(R.string.action_back)) }
                }
                if (step < total - 1) {
                    BigButton(
                        stringResource(if (step == 0) R.string.onb_get_started else R.string.action_next), null,
                        { step++ }, Modifier.weight(1f),
                    )
                } else {
                    BigButton(
                        stringResource(R.string.onb_finish_start), Icons.Filled.Hearing,
                        { finish(MainActivity.hasMic(context)) }, Modifier.weight(1.4f),
                    )
                }
            }
            if (step == total - 1) {
                TextButton(
                    onClick = { finish(false) },
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.onb_finish_later)) }
            }
        }
    }
}

@Composable
private fun Welcome() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(120.dp).background(HM.Primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Hearing, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
        }
    }
    Text(stringResource(R.string.onb_welcome_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.onb_welcome_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Feature(Icons.Filled.Notifications, stringResource(R.string.onb_feature_alerts))
    Feature(Icons.Filled.RecordVoiceOver, stringResource(R.string.onb_feature_talk))
    Feature(Icons.Filled.Vibration, stringResource(R.string.onb_feature_feel))
    // Safety statement must appear in onboarding (spec 1.2)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HM.CardOutline),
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
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Permissions(onDone: () -> Unit) {
    val context = LocalContext.current
    var micGranted by remember { mutableStateOf(MainActivity.hasMic(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        asked = true
        micGranted = r[Manifest.permission.RECORD_AUDIO] == true || MainActivity.hasMic(context)
        if (micGranted) onDone()
    }
    Text(stringResource(R.string.onb_perm_title), style = MaterialTheme.typography.headlineSmall)
    // Rationale before the system dialog (heuristic 5)
    PermissionCard(Icons.Filled.Mic, stringResource(R.string.onb_perm_mic), stringResource(R.string.onb_perm_mic_why), micGranted)
    if (Build.VERSION.SDK_INT >= 33) {
        PermissionCard(Icons.Filled.Notifications, stringResource(R.string.onb_perm_notif), stringResource(R.string.onb_perm_notif_why), false)
    }
    Text(stringResource(R.string.onb_perm_privacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (micGranted) {
        Text(stringResource(R.string.onb_perm_done), style = MaterialTheme.typography.titleMedium, color = HM.Success)
    } else {
        BigButton(stringResource(R.string.onb_perm_allow), Icons.Filled.CheckCircle, {
            launcher.launch(
                buildList {
                    add(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                }.toTypedArray(),
            )
        })
        if (asked) {
            // Permission denied state: explain, never block
            Text(stringResource(R.string.onb_perm_denied), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun PermissionCard(icon: ImageVector, title: String, why: String, granted: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HM.CardOutline),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(why, style = MaterialTheme.typography.bodyMedium)
            }
            if (granted) Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.state_on), tint = HM.Success)
        }
    }
}

@Composable
private fun LocationPermission() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(SosHelper.hasLocationPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = SosHelper.hasLocationPermission(context)
    }

    Text(stringResource(R.string.onb_location_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onb_location_body), style = MaterialTheme.typography.bodyLarge)
    PermissionCard(
        Icons.Filled.LocationOn,
        stringResource(R.string.onb_location_title),
        stringResource(R.string.contacts_location_why),
        granted,
    )
    if (!granted) {
        BigOutlinedButton(
            text = stringResource(R.string.action_allow_location),
            icon = Icons.Filled.LocationOn,
            onClick = {
                launcher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ),
                )
            },
        )
    } else {
        Text(stringResource(R.string.contacts_location_on), style = MaterialTheme.typography.titleMedium, color = HM.Success)
    }
    Text(stringResource(R.string.onb_location_optional), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Preferences(prefs: UserPreferences, app: HearMeApp) {
    val context = LocalContext.current
    Text(stringResource(R.string.onb_pref_title), style = MaterialTheme.typography.headlineSmall)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Language, contentDescription = null); Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.onb_pref_language), style = MaterialTheme.typography.titleMedium)
    }
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifEmpty { java.util.Locale.getDefault().language }
    val langs = listOf("en" to "English", "ur" to "اردو")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        langs.forEachIndexed { i, (tag, label) ->
            SegmentedButton(
                selected = current.startsWith(tag),
                onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) },
                shape = SegmentedButtonDefaults.itemShape(i, langs.size),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(label, fontSize = 18.sp) }
        }
    }
    var scale by remember(prefs.textScale) { mutableFloatStateOf(prefs.textScale) }
    Text(stringResource(R.string.set_text_size, (scale * 100).toInt()), style = MaterialTheme.typography.titleMedium)
    Slider(
        value = scale, onValueChange = { scale = it },
        onValueChangeFinished = { app.appScope.launch { app.settings.setTextScale(scale) } },
        valueRange = 0.85f..2f, steps = 22,
        modifier = Modifier.semantics { contentDescription = context.getString(R.string.set_text_size_cd) },
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HM.CardOutline),
    ) {
        Text(stringResource(R.string.set_text_preview), fontSize = (16 * scale / prefs.textScale).sp, modifier = Modifier.padding(14.dp))
    }
    Text(stringResource(R.string.onb_pref_mode), style = MaterialTheme.typography.titleMedium)
    ModeChips(selected = prefs.mode, onSelect = { m: Mode -> app.appScope.launch { app.settings.setMode(m) } })
    Text(stringResource(modeHint(prefs.mode)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TestAlerts(app: HearMeApp, mode: Mode) {
    Text(stringResource(R.string.onb_test_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onb_test_body), style = MaterialTheme.typography.bodyLarge)
    TestAlertButtons(onTest = { app.dispatcher.testAsync(it, mode) })
    Spacer(Modifier.height(4.dp))
    Text(stringResource(R.string.onb_test_flash_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(R.string.onb_test_ready), style = MaterialTheme.typography.titleMedium)
}
