@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.talk

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearme.app.R
import com.hearme.app.data.SignTemplate
import com.hearme.app.domain.MessageSource
import com.hearme.app.ml.SignModel
import com.hearme.app.ml.SignSource
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ConfirmDialog
import com.hearme.app.ui.components.ErrorBanner
import com.hearme.app.ui.components.InfoCard
import com.hearme.app.ui.components.SectionCard
import com.hearme.app.ui.components.SectionHeader
import com.hearme.app.ui.components.rememberHaptic
import com.hearme.app.ui.theme.HM
import java.util.concurrent.Executors

/**
 * Sign to text (beta). Flow: Start -> camera preview -> hand found -> trained model or taught
 * signs recognise a supported sign -> English word -> words build a sentence -> Speak / Show card
 * / Clear. Only supported signs are recognised; everything else shows "Sign not recognised".
 */
@Composable
fun SignTab(vm: TalkViewModel, onShowCard: (String) -> Unit) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    var running by rememberSaveable { mutableStateOf(false) }
    val templates by vm.templates.collectAsStateWithLifecycle()
    val model = vm.signEngine.model

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // What this mode can do (honest limits, spec 8.4)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.sign_beta), color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.background(HM.Custom, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.sign_limits), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        VocabularyCard(model, templates)

        when {
            !vm.signEngine.isModelAvailable() -> ErrorBanner(stringResource(R.string.sign_model_missing), null, {})
            !hasCamera -> CameraRationale { launcher.launch(Manifest.permission.CAMERA) }
            else -> {
                if (running) SignCamera(vm) else CameraPlaceholder()
                BigButton(
                    stringResource(if (running) R.string.sign_stop else R.string.sign_start),
                    if (running) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    onClick = { running = !running },
                    container = if (running) HM.Critical else MaterialTheme.colorScheme.primary,
                    content = Color.White,
                )
                if (running) SignStatusLine(vm)
                SentenceCard(vm, onShowCard)
                if (running) TeachSigns(vm, templates)
                if (running) TrainingData(vm)
            }
        }
        vm.signEngine.modelProblem?.let { ErrorBanner(stringResource(R.string.sign_trained_invalid, it), null, {}) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VocabularyCard(model: SignModel?, templates: List<SignTemplate>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val words = (model?.labels?.filter { it != SignModel.NONE_LABEL }?.map { SignModel.displayLabel(it) } ?: emptyList()) +
        templates.map { it.label }
    SectionCard(
        title = stringResource(R.string.sign_vocab_title, words.distinct().size),
        icon = Icons.Filled.PanTool,
    ) {
        Text(
            stringResource(if (model != null) R.string.sign_vocab_model_on else R.string.sign_vocab_model_off),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (words.isEmpty()) {
            Text(stringResource(R.string.sign_no_signs_yet), style = MaterialTheme.typography.bodyMedium)
        } else {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (expanded) R.string.action_less else R.string.sign_vocab_show))
            }
            if (expanded) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    words.distinct().forEach { w -> AssistChip(onClick = {}, label = { Text(w) }) }
                }
            }
        }
    }
}

@Composable
private fun CameraRationale(onAllow: () -> Unit) {
    SectionCard(title = stringResource(R.string.action_allow_camera), icon = Icons.Filled.CameraAlt) {
        Text(stringResource(R.string.sign_camera_why), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        BigButton(stringResource(R.string.action_allow_camera), Icons.Filled.CameraAlt, onAllow)
    }
}

@Composable
private fun CameraPlaceholder() {
    Box(
        Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.sign_camera_off), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SignCamera(vm: TalkViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hands by vm.hands.collectAsStateWithLifecycle()
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        if (!vm.startSign()) vm.cameraFailed()
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { it.setAnalyzer(executor) { img -> vm.signEngine.analyze(img) } }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
            }.onFailure { vm.cameraFailed() }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { future.get().unbindAll() }
            vm.stopSign()
            executor.shutdown()
        }
    }

    Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Color.Black, RoundedCornerShape(16.dp))) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            hands.hands.forEach { hand ->
                hand.forEach { (x, y) -> drawCircle(HM.Accent, radius = 5.dp.toPx(), center = Offset(x * size.width, y * size.height)) }
            }
        }
    }
}

@Composable
private fun SignStatusLine(vm: TalkViewModel) {
    val status by vm.signStatus.collectAsStateWithLifecycle()
    val guess by vm.guess.collectAsStateWithLifecycle()
    val (color, text) = when (status) {
        SignStatus.STOPPED, SignStatus.STARTING -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.sign_status_starting)
        SignStatus.NO_HAND -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.sign_no_hand)
        SignStatus.READING -> HM.Medium to stringResource(R.string.sign_status_reading)
        SignStatus.RECOGNISED -> HM.Success to stringResource(
            R.string.sign_status_recognised, guess?.label.orEmpty(), ((guess?.confidence ?: 0f) * 100).toInt(),
        )
        SignStatus.UNSUPPORTED -> HM.High to stringResource(R.string.sign_status_unsupported)
        SignStatus.CAMERA_ERROR -> HM.Critical to stringResource(R.string.sign_status_camera_error)
    }
    Row(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp).background(color, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = color)
    }
    if (status == SignStatus.RECOGNISED && guess?.source == SignSource.TAUGHT) {
        Text(stringResource(R.string.sign_from_taught), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SentenceCard(vm: TalkViewModel, onShowCard: (String) -> Unit) {
    val sentence by vm.sentence.collectAsStateWithLifecycle()
    val haptic = rememberHaptic()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.sign_sentence_title), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                sentence.ifEmpty { stringResource(R.string.sign_sentence_empty) },
                style = if (sentence.isEmpty()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = if (sentence.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                modifier = Modifier.heightIn(min = 48.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BigButton(
                    stringResource(R.string.action_speak), Icons.AutoMirrored.Filled.VolumeUp,
                    { haptic(); vm.speakSentence() }, Modifier.weight(1f), enabled = sentence.isNotBlank(),
                )
                IconButton(onClick = { vm.addMine(sentence, MessageSource.SIGN); onShowCard(sentence) }, enabled = sentence.isNotBlank(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.Fullscreen, contentDescription = stringResource(R.string.action_show_card))
                }
                IconButton(onClick = vm::undoWord, enabled = sentence.isNotBlank(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.sign_undo_word))
                }
                IconButton(onClick = vm::clearSentence, enabled = sentence.isNotBlank(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear))
                }
            }
        }
    }
}

/** Taught signs (from version 1.0, kept): 3 captures of a still hand shape. */
@Composable
private fun TeachSigns(vm: TalkViewModel, templates: List<SignTemplate>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var teachName by remember { mutableStateOf<String?>(null) }
    val samples = remember { mutableStateListOf<FloatArray>() }
    var noHandMsg by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<SignTemplate?>(null) }

    SectionHeader(stringResource(R.string.sign_supported, templates.size)) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (expanded) R.string.action_less else R.string.action_more_options))
        }
    }
    if (!expanded) return
    val name = teachName
    if (name != null) {
        SectionCard(title = stringResource(R.string.sign_teach_title), icon = Icons.Filled.School) {
            OutlinedTextField(
                value = name, onValueChange = { teachName = it },
                label = { Text(stringResource(R.string.sign_teach_word)) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.sign_teach_steps, samples.size, TEACH_SAMPLES), style = MaterialTheme.typography.bodyLarge)
            LinearProgressIndicator(progress = { samples.size / TEACH_SAMPLES.toFloat() }, modifier = Modifier.fillMaxWidth())
            if (noHandMsg) Text(stringResource(R.string.sign_no_hand), color = MaterialTheme.colorScheme.error)
            BigButton(
                stringResource(R.string.sign_capture), Icons.Filled.CameraAlt,
                onClick = {
                    val f = vm.captureSample()
                    noHandMsg = f == null
                    if (f != null && samples.size < TEACH_SAMPLES) samples += f
                },
                enabled = samples.size < TEACH_SAMPLES,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { teachName = null; samples.clear() }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.action_cancel))
                }
                BigButton(
                    stringResource(R.string.action_save), null,
                    onClick = { vm.saveSign(name, samples.toList()); teachName = null; samples.clear() },
                    modifier = Modifier.weight(1f),
                    enabled = samples.size >= TEACH_SAMPLES && name.isNotBlank(),
                )
            }
        }
        return
    }
    InfoCard(stringResource(R.string.sign_teach_hint), Icons.Filled.School)
    BigButton(
        stringResource(R.string.sign_teach_button), Icons.Filled.AddCircle,
        onClick = { teachName = ""; samples.clear() },
        container = MaterialTheme.colorScheme.secondary, content = MaterialTheme.colorScheme.onSecondary,
    )
    templates.forEach { t ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.sign_examples, t.samples.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = { toDelete = t }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete_named, t.label))
            }
        }
    }
    toDelete?.let { t ->
        ConfirmDialog(
            title = stringResource(R.string.sign_delete_title, t.label),
            text = stringResource(R.string.sign_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = { vm.deleteSign(t); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}

/** Collects examples for training a real sign model on a computer (tools/sign_training). */
@Composable
private fun TrainingData(vm: TalkViewModel) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var label by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val counts by vm.datasetCounts.collectAsStateWithLifecycle()
    val recording by vm.recordingExample.collectAsStateWithLifecycle()
    val okMsg = stringResource(R.string.sign_data_saved)
    val failMsg = stringResource(R.string.sign_no_hand)

    SectionHeader(stringResource(R.string.sign_data_title)) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (expanded) R.string.action_less else R.string.action_more_options))
        }
    }
    if (!expanded) return
    SectionCard(title = stringResource(R.string.sign_data_title), icon = Icons.Filled.FiberManualRecord) {
        Text(stringResource(R.string.sign_data_hint), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = label, onValueChange = { label = it },
            label = { Text(stringResource(R.string.sign_data_label)) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        BigButton(
            stringResource(if (recording) R.string.sign_data_recording else R.string.sign_data_record),
            Icons.Filled.FiberManualRecord,
            onClick = {
                vm.recordExample(label) { ok -> Toast.makeText(context, if (ok) okMsg else failMsg, Toast.LENGTH_SHORT).show() }
            },
            enabled = label.isNotBlank() && !recording,
            container = HM.Critical, content = Color.White,
        )
        if (counts.isEmpty()) {
            Text(stringResource(R.string.sign_data_empty), style = MaterialTheme.typography.bodyMedium)
        } else {
            counts.forEach { (l, n) ->
                Text("$l: $n", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(min = 120.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        vm.dataset.shareIntent()?.let { context.startActivity(Intent.createChooser(it, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.sign_data_share))
                }
                OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.action_delete))
                }
            }
        }
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.sign_data_delete_title),
            text = stringResource(R.string.sign_data_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = { vm.clearDataset(); confirmClear = false },
            onDismiss = { confirmClear = false },
        )
    }
}

private const val TEACH_SAMPLES = 3
