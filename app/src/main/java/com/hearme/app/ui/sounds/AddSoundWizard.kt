@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.sounds

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hearme.app.HearMeApp
import com.hearme.app.MainActivity
import com.hearme.app.R
import com.hearme.app.data.SoundProfile
import com.hearme.app.domain.Mode
import com.hearme.app.domain.PriorityEngine
import com.hearme.app.domain.Severity
import com.hearme.app.ml.ModelMissingException
import com.hearme.app.ml.SoundEngine
import com.hearme.app.service.ListeningState
import com.hearme.app.service.ListeningStatus
import com.hearme.app.service.SoundMonitorService
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ErrorBanner
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.InfoCard
import com.hearme.app.ui.components.SeverityBadge
import com.hearme.app.ui.components.rememberHaptic
import com.hearme.app.ui.severityHint
import com.hearme.app.ui.theme.HM
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class RecordProblem { TOO_QUIET, MIC_BUSY, MODEL_MISSING }
enum class TestResult { RUNNING, FOUND, NOT_FOUND }

class AddSoundViewModel(private val app: HearMeApp) : ViewModel() {
    private val _samples = MutableStateFlow<List<FloatArray>>(emptyList())
    val samples = _samples.asStateFlow()
    private val _recording = MutableStateFlow(false)
    val recording = _recording.asStateFlow()
    private val _level = MutableStateFlow(0f)
    val level = _level.asStateFlow()
    private val _problem = MutableStateFlow<RecordProblem?>(null)
    val problem = _problem.asStateFlow()
    private val _test = MutableStateFlow<TestResult?>(null)
    val test = _test.asStateFlow()
    private var pausedAlerts = false

    val modelAvailable = app.soundEngine.isModelAvailable()

    fun takeMic() {
        if (ListeningState.status.value == ListeningStatus.On) {
            SoundMonitorService.send(app, SoundMonitorService.ACTION_PAUSE_CAPTURE)
            pausedAlerts = true
        }
    }

    fun releaseMic() {
        if (pausedAlerts) {
            pausedAlerts = false
            SoundMonitorService.send(app, SoundMonitorService.ACTION_RESUME_CAPTURE)
        }
    }

    fun record() {
        if (_recording.value) return
        _problem.value = null
        _recording.value = true
        viewModelScope.launch {
            try {
                val v = app.soundEngine.recordSample(3f, app.settings.current().boostQuietSounds) { _level.value = (it * 8f).coerceIn(0f, 1f) }
                if (app.soundEngine.isMostlySilence(v)) _problem.value = RecordProblem.TOO_QUIET
                else _samples.value = _samples.value + v
            } catch (e: ModelMissingException) {
                _problem.value = RecordProblem.MODEL_MISSING
            } catch (e: Exception) {
                _problem.value = RecordProblem.MIC_BUSY
            } finally {
                _recording.value = false
                _level.value = 0f
            }
        }
    }

    fun undoLast() { _samples.value = _samples.value.dropLast(1) }

    /** "Play the sound now and see if HearMe notices" (up to ~8 s). */
    fun runTest() {
        _test.value = TestResult.RUNNING
        viewModelScope.launch {
            val probe = SoundProfile(builtinKey = null, customName = "", severities = emptyMap(), embeddings = _samples.value)
            val threshold = PriorityEngine.thresholdFor(probe)
            var found = false
            try {
                repeat(4) {
                    if (found) return@repeat
                    val v = app.soundEngine.recordSample(2f, app.settings.current().boostQuietSounds) { l -> _level.value = (l * 8f).coerceIn(0f, 1f) }
                    val best = _samples.value.maxOfOrNull { SoundEngine.cosine(v, it) } ?: 0f
                    if (best >= threshold && !app.soundEngine.isMostlySilence(v)) found = true
                }
            } catch (_: Exception) { }
            _level.value = 0f
            _test.value = if (found) TestResult.FOUND else TestResult.NOT_FOUND
        }
    }

    fun save(name: String, severity: Severity, onDone: () -> Unit) = viewModelScope.launch {
        app.db.sounds().insert(
            SoundProfile(
                builtinKey = null, customName = name.trim(),
                severities = Mode.entries.associateWith { severity },
                embeddings = _samples.value,
            ),
        )
        onDone()
    }

    override fun onCleared() {
        releaseMic()
        super.onCleared()
    }
}

/** Custom sound training wizard (FR-05): 4 short steps, Back and Cancel always available. */
@Composable
fun AddSoundWizard(onClose: () -> Unit) {
    val vm = appViewModel { AddSoundViewModel(it) }
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(1) }
    var name by rememberSaveable { mutableStateOf("") }
    var severity by rememberSaveable { mutableStateOf(Severity.HIGH) }
    val samples by vm.samples.collectAsStateWithLifecycle()
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) vm.record() }

    DisposableEffect(Unit) {
        vm.takeMic()
        onDispose { vm.releaseMic() }
    }
    BackHandler { if (step > 1) step-- else onClose() }

    val canNext = when (step) {
        1 -> name.isNotBlank()
        2 -> samples.size >= MIN_SAMPLES // heuristic 5: Next disabled until 3 samples exist
        else -> true
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        HMTopBar(stringResource(R.string.wizard_title), onBack = { if (step > 1) step-- else onClose() }, actions = {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
        })
        // Stepper (visibility of progress, heuristic 1)
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.wizard_step_of, step, 4, stringResource(stepTitle(step))),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { step / 4f }, modifier = Modifier.fillMaxWidth().height(8.dp))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!vm.modelAvailable) ErrorBanner(stringResource(R.string.error_model_missing), null, {})
            when (step) {
                1 -> StepName(name) { name = it }
                2 -> StepRecord(vm) {
                    if (MainActivity.hasMic(context)) vm.record() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                3 -> StepTest(vm, name, onMoreSamples = { step = 2 })
                else -> StepSeverity(name, severity) { severity = it }
            }
        }
        // Back / Next in the thumb zone (DP12)
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { if (step > 1) step-- else onClose() },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                shape = RoundedCornerShape(50),
            ) { Text(stringResource(if (step > 1) R.string.action_back else R.string.action_cancel)) }
            val saved = stringResource(R.string.wizard_saved, name.trim())
            BigButton(
                text = stringResource(if (step < 4) R.string.action_next else R.string.action_save),
                icon = null,
                enabled = canNext,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (step < 4) step++
                    else vm.save(name, severity) {
                        Toast.makeText(context, saved, Toast.LENGTH_LONG).show() // closure (Shneiderman)
                        onClose()
                    }
                },
            )
        }
    }
}

private fun stepTitle(step: Int) = when (step) {
    1 -> R.string.wizard_step_name
    2 -> R.string.wizard_step_record
    3 -> R.string.wizard_step_test
    else -> R.string.wizard_step_alert
}

@Composable
private fun StepName(name: String, onChange: (String) -> Unit) {
    Text(stringResource(R.string.wizard_name_q), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(
        value = name, onValueChange = onChange,
        label = { Text(stringResource(R.string.wizard_name_label)) },
        placeholder = { Text(stringResource(R.string.wizard_name_example)) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.titleMedium,
    )
    InfoCard(stringResource(R.string.wizard_name_tip), Icons.Filled.Lightbulb)
}

@Composable
private fun StepRecord(vm: AddSoundViewModel, onRecord: () -> Unit) {
    val samples by vm.samples.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val problem by vm.problem.collectAsStateWithLifecycle()
    val haptic = rememberHaptic()

    Text(stringResource(R.string.wizard_record_q), style = MaterialTheme.typography.headlineSmall)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Big record button
        Box(
            Modifier.size(140.dp).background(if (recording) HM.Critical else MaterialTheme.colorScheme.primary, CircleShape)
                .selectable(selected = recording, enabled = !recording && samples.size < MAX_SAMPLES, role = Role.Button) { haptic(); onRecord() },
            contentAlignment = Alignment.Center,
        ) {
            if (recording) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(120.dp), strokeWidth = 6.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                Text(
                    stringResource(if (recording) R.string.wizard_recording else R.string.wizard_tap_record),
                    color = Color.White, style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
    if (recording) LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth().height(10.dp))

    // Sample dots
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        repeat(MAX_SAMPLES) { i ->
            Icon(
                if (i < samples.size) Icons.Filled.CheckCircle else if (i < MIN_SAMPLES) Icons.Filled.FiberManualRecord else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (i < samples.size) HM.Success else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(32.dp).padding(2.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.wizard_recorded_of, samples.size, MAX_SAMPLES, MIN_SAMPLES), style = MaterialTheme.typography.bodyLarge)
    }
    if (samples.isNotEmpty() && !recording) {
        TextButton(onClick = vm::undoLast, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Filled.Undo, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.wizard_remove_last))
        }
    }
    problem?.let {
        ErrorBanner(
            stringResource(
                when (it) {
                    RecordProblem.TOO_QUIET -> R.string.wizard_too_quiet
                    RecordProblem.MIC_BUSY -> R.string.wizard_mic_failed
                    RecordProblem.MODEL_MISSING -> R.string.error_model_missing
                },
            ),
            if (it == RecordProblem.MODEL_MISSING) null else stringResource(R.string.action_try_again),
            onRecord,
        )
    }
    InfoCard(stringResource(R.string.wizard_record_tip), Icons.Filled.Lightbulb)
}

@Composable
private fun StepTest(vm: AddSoundViewModel, name: String, onMoreSamples: () -> Unit) {
    val result by vm.test.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    Text(stringResource(R.string.wizard_test_q, name), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.wizard_test_hint), style = MaterialTheme.typography.bodyLarge)
    BigButton(
        stringResource(if (result == null) R.string.wizard_test_start else R.string.wizard_test_again),
        Icons.Filled.Hearing, vm::runTest, enabled = result != TestResult.RUNNING,
    )
    when (result) {
        TestResult.RUNNING -> {
            Text(stringResource(R.string.wizard_test_listening), style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth().height(10.dp))
        }
        TestResult.FOUND -> Card(
            colors = CardDefaults.cardColors(containerColor = HM.Success, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.wizard_test_found, name), style = MaterialTheme.typography.titleMedium)
            }
        }
        TestResult.NOT_FOUND -> {
            ErrorBanner(stringResource(R.string.wizard_test_not_found), stringResource(R.string.wizard_add_samples), onMoreSamples)
            Text(stringResource(R.string.wizard_test_can_continue), style = MaterialTheme.typography.bodyMedium)
        }
        null -> Text(stringResource(R.string.wizard_test_optional), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StepSeverity(name: String, severity: Severity, onPick: (Severity) -> Unit) {
    Text(stringResource(R.string.wizard_alert_q, name), style = MaterialTheme.typography.headlineSmall)
    Column(Modifier.semantics { selectableGroup() }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Severity.CRITICAL, Severity.HIGH, Severity.MEDIUM, Severity.LOW).forEach { s ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (s == severity) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().selectable(selected = s == severity, role = Role.RadioButton) { onPick(s) },
            ) {
                Row(Modifier.padding(12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = s == severity, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        SeverityBadge(s)
                        Text(stringResource(severityHint(s)), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    Text(stringResource(R.string.wizard_alert_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val MIN_SAMPLES = 3
private const val MAX_SAMPLES = 5
