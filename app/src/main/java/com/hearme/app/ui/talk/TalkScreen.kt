@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.talk

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearme.app.R
import com.hearme.app.data.Message
import com.hearme.app.domain.MessageSource
import com.hearme.app.ml.CaptionState
import com.hearme.app.ml.SpeechError
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ConfirmDialog
import com.hearme.app.ui.components.ErrorBanner
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.InfoCard
import com.hearme.app.ui.components.SectionHeader
import com.hearme.app.ui.components.ShowCardDialog
import com.hearme.app.ui.components.rememberHaptic
import com.hearme.app.ui.home.openAppSettings
import com.hearme.app.ui.theme.HM

@Composable
fun TalkScreen(startTab: Int) {
    val vm = appViewModel { TalkViewModel(it) }
    var tab by rememberSaveable(startTab) { mutableIntStateOf(startTab.coerceIn(0, 1)) }
    var cardText by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        HMTopBar(stringResource(R.string.tab_talk))
        TabRow(selectedTabIndex = tab) {
            listOf(
                Triple(R.string.talk_listen, Icons.Filled.Mic, 0),
                Triple(R.string.talk_type, Icons.Filled.Keyboard, 1),
            ).forEach { (label, icon, i) ->
                Tab(
                    selected = tab == i,
                    onClick = { if (tab == 0 && i != 0) vm.stopCaptions(); tab = i },
                    text = { Text(stringResource(label), style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(icon, contentDescription = null) },
                    modifier = Modifier.heightIn(min = 64.dp),
                )
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> ListenTab(vm, onShowCard = { cardText = it })
                else -> TypeTab(vm, onShowCard = { cardText = it })
            }
        }
    }
    cardText?.let { ShowCardDialog(it, onClose = { cardText = null }) }
}

// ------------------------------------------------------------------ Listen

@Composable
private fun ListenTab(vm: TalkViewModel, onShowCard: (String) -> Unit) {
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val partial by vm.partial.collectAsStateWithLifecycle()
    val on by vm.captionsOn.collectAsStateWithLifecycle()
    val error by vm.captionError.collectAsStateWithLifecycle()
    val captionState by vm.captionState.collectAsStateWithLifecycle()
    var askOnline by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.startCaptions() }

    // Leaving Listen (or the Talk tab) always releases the microphone back to sound alerts.
    DisposableEffect(Unit) { onDispose { vm.stopCaptions() } }

    LaunchedEffect(messages.size, partial) {
        val count = messages.size + if (partial.isNotEmpty()) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        // Controls: start/stop, language, text size
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(
                    text = stringResource(if (on) R.string.captions_stop else R.string.captions_start),
                    icon = if (on) Icons.Filled.Stop else Icons.Filled.Mic,
                    onClick = {
                        if (on) vm.stopCaptions()
                        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startCaptions()
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.weight(1f),
                    container = if (on) HM.Critical else MaterialTheme.colorScheme.primary,
                    content = Color.White,
                )
                FilledIconButton(onClick = { vm.changeCaptionSize(-2) }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = stringResource(R.string.captions_smaller))
                }
                FilledIconButton(onClick = { vm.changeCaptionSize(2) }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = stringResource(R.string.captions_bigger))
                }
            }
            Spacer(Modifier.height(8.dp))
            LanguageToggle(prefs.captionLanguage, vm::setCaptionLanguage)
        }

        error?.let { e ->
            ErrorBanner(
                message = stringResource(
                    when (e) {
                        SpeechError.NO_SERVICE -> R.string.captions_err_no_service
                        SpeechError.NO_INTERNET -> R.string.captions_err_no_internet
                        SpeechError.MIC_BUSY -> R.string.captions_err_mic_busy
                        SpeechError.PERMISSION -> R.string.error_mic_permission
                        SpeechError.LANGUAGE ->
                            if (prefs.cloudCaptionsEnabled) R.string.captions_err_language_online else R.string.captions_err_language
                    },
                ),
                actionLabel = stringResource(
                    when {
                        e == SpeechError.PERMISSION -> R.string.action_open_settings
                        e == SpeechError.LANGUAGE && !prefs.cloudCaptionsEnabled -> R.string.captions_allow_online
                        else -> R.string.action_try_again
                    },
                ),
                onAction = {
                    when {
                        e == SpeechError.PERMISSION -> openAppSettings(context)
                        e == SpeechError.LANGUAGE && !prefs.cloudCaptionsEnabled -> askOnline = true
                        else -> vm.startCaptions()
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (on) {
            CaptionStatusRow(captionState)
            InfoCard(stringResource(R.string.captions_alerts_paused), Icons.Filled.Mic, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        if (askOnline) {
            ConfirmDialog(
                title = stringResource(R.string.set_cloud_consent_title),
                text = stringResource(R.string.set_cloud_consent_text),
                confirmLabel = stringResource(R.string.set_cloud_consent_yes),
                onConfirm = { askOnline = false; vm.allowOnlineAndRetry() },
                onDismiss = { askOnline = false },
            )
        }

        // Caption list
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && partial.isEmpty()) {
                item {
                    Text(
                        stringResource(if (on) R.string.captions_waiting else R.string.captions_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(messages, key = { it.id }) { m -> CaptionBubble(m, prefs.captionTextSp, onShowCard) }
            if (partial.isNotEmpty()) {
                item(key = "partial") {
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(
                            partial,
                            style = TextStyle(fontSize = prefs.captionTextSp.sp, lineHeight = (prefs.captionTextSp * 1.4f).sp, fontStyle = FontStyle.Italic),
                        )
                        Text(stringResource(R.string.captions_still_listening), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (messages.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 8.dp)) {
                TextButton(onClick = vm::clearConversation, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.captions_clear))
                }
            }
        }
        ReplyBar(vm, onShowCard)
    }
}

@Composable
private fun LanguageToggle(lang: String, onChange: (String) -> Unit) {
    val options = listOf("ur-PK" to R.string.lang_urdu, "en-US" to R.string.lang_english)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (code, label) ->
            SegmentedButton(
                selected = lang == code,
                onClick = { onChange(code) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(label)) }
        }
    }
}

/** Caption bubble: other person on the left, my replies on the right; low-confidence = dotted note (DP7). */
@Composable
private fun CaptionBubble(m: Message, sizeSp: Int, onShowCard: (String) -> Unit) {
    val mine = m.speakerLabel == "me"
    val lowConfidence = m.confidence != null && m.confidence < 0.5f
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Card(
            onClick = { onShowCard(m.text) },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.widthIn(max = 340.dp),
            border = BorderStroke(1.dp, HM.CardOutline),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    stringResource(
                        when {
                            !mine -> R.string.speaker_other
                            m.source == MessageSource.SIGN -> R.string.speaker_me_signed
                            else -> R.string.speaker_me
                        },
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    m.text,
                    style = TextStyle(
                        fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.4f).sp,
                        textDecoration = if (lowConfidence) TextDecoration.Underline else TextDecoration.None,
                    ),
                )
                if (lowConfidence) {
                    Text(stringResource(R.string.captions_low_confidence), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun QuickPhrases(vm: TalkViewModel, onPick: (String) -> Unit) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val defaults = stringArrayResource(R.array.default_quick_phrases).toList()
    val phrases = prefs.quickPhrases.ifEmpty { defaults }
    val haptic = rememberHaptic()
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        phrases.forEach { p ->
            AssistChip(
                onClick = { haptic(); onPick(p) },
                label = { Text(p, style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/** Reply by typing during a conversation: quick phrases + text field + Speak. */
@Composable
private fun ReplyBar(vm: TalkViewModel, onShowCard: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val haptic = rememberHaptic()
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 8.dp),
    ) {
        QuickPhrases(vm) { vm.speak(it) }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.type_to_speak_hint)) },
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { vm.speak(text); text = "" }),
                maxLines = 3,
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { haptic(); vm.speak(text); text = "" },
                enabled = text.isNotBlank(),
                modifier = Modifier.size(56.dp),
            ) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.action_speak)) }
            IconButton(onClick = { if (text.isNotBlank()) onShowCard(text) }, enabled = text.isNotBlank(), modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.Fullscreen, contentDescription = stringResource(R.string.action_show_card))
            }
        }
    }
}

// ------------------------------------------------------------------ Type

@Composable
private fun TypeTab(vm: TalkViewModel, onShowCard: (String) -> Unit) {
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val problem by vm.ttsProblem.collectAsStateWithLifecycle()
    val speaking by vm.speaking.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var editIndex by rememberSaveable { mutableIntStateOf(-1) }
    var editText by rememberSaveable { mutableStateOf("") }
    val defaults = stringArrayResource(R.array.default_quick_phrases).toList()
    val phrases = prefs.quickPhrases.ifEmpty { defaults }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (problem == TtsProblem.VOICE_MISSING || problem == TtsProblem.NO_ENGINE) {
            ErrorBanner(
                stringResource(if (problem == TtsProblem.NO_ENGINE) R.string.tts_no_engine else R.string.tts_voice_missing),
                stringResource(R.string.action_install_voice),
                onAction = {
                    runCatching {
                        context.startActivity(Intent("android.speech.tts.engine.INSTALL_TTS_DATA").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            )
        }
        if (problem == TtsProblem.NOT_READY) {
            InfoCard(stringResource(R.string.tts_getting_ready), Icons.AutoMirrored.Filled.VolumeUp)
        }
        // Spoken output is silent when media volume is 0 - a common reason "Speak does nothing".
        var muted by remember { mutableStateOf(vm.isVolumeMuted()) }
        if (muted) {
            ErrorBanner(stringResource(R.string.tts_volume_off), stringResource(R.string.tts_raise_volume), onAction = { vm.raiseVolume(); muted = vm.isVolumeMuted() })
        }
        if (speaking) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tts_speaking), style = MaterialTheme.typography.titleMedium, color = HM.Success, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::stopSpeaking, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_stop)) }
            }
        }
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            label = { Text(stringResource(R.string.type_what_to_say)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            textStyle = MaterialTheme.typography.headlineSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(stringResource(R.string.action_speak), Icons.AutoMirrored.Filled.VolumeUp, { vm.speak(text) }, Modifier.weight(1f), enabled = text.isNotBlank())
            BigButton(
                stringResource(R.string.action_show_card), Icons.Filled.Fullscreen,
                { vm.addMine(text, MessageSource.TYPED); onShowCard(text) }, Modifier.weight(1f), enabled = text.isNotBlank(),
                container = MaterialTheme.colorScheme.secondary, content = MaterialTheme.colorScheme.onSecondary,
            )
        }
        if (text.isNotEmpty()) {
            TextButton(onClick = { text = "" }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Close, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.action_clear))
            }
        }

        Text(stringResource(R.string.tts_speed, "%.1f".format(prefs.ttsSpeed)), style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = prefs.ttsSpeed, onValueChange = vm::setTtsSpeed, valueRange = 0.5f..1.5f, steps = 9,
            modifier = Modifier.semantics { contentDescription = context.getString(R.string.tts_speed_cd) },
        )

        SectionHeader(stringResource(R.string.quick_phrases)) {
            TextButton(onClick = { editing = !editing }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (editing) R.string.action_done else R.string.action_edit))
            }
        }
        Text(stringResource(R.string.quick_phrases_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        phrases.forEachIndexed { index, p ->
            Card(
                onClick = { if (!editing) { text = p; vm.speak(p) } },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, HM.CardOutline),
            ) {
                Row(Modifier.padding(horizontal = 16.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (editing) {
                        if (editIndex == index) {
                            OutlinedTextField(
                                value = editText,
                                onValueChange = { editText = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            TextButton(
                                onClick = {
                                    val trimmed = editText.trim()
                                    if (trimmed.isNotBlank()) {
                                        vm.setQuickPhrases(phrases.mapIndexed { i, value -> if (i == index) trimmed else value }.distinct())
                                    }
                                    editIndex = -1
                                    editText = ""
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(stringResource(R.string.action_save)) }
                        } else {
                            Text(p, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                editIndex = index
                                editText = p
                            }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                            }
                            IconButton(onClick = { vm.setQuickPhrases(phrases - p) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_remove_phrase, p))
                            }
                        }
                    } else {
                        Text(p, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                    }
                }
            }
        }
        if (text.isNotBlank() && text.trim() !in phrases) {
            TextButton(onClick = { vm.setQuickPhrases(phrases + text.trim()) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.quick_phrases_save))
            }
        }

        val recentMine = messages.filter { it.speakerLabel == "me" }.takeLast(5).reversed()
        if (recentMine.isNotEmpty()) {
            SectionHeader(stringResource(R.string.type_recent))
            recentMine.forEach { m ->
                TextButton(onClick = { text = m.text }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(m.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}


/** Clear "what is happening" line for captions (heuristic 1: visibility of system status). */
@Composable
private fun CaptionStatusRow(state: CaptionState) {
    val (color, text) = when (state) {
        CaptionState.STARTING, CaptionState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.captions_state_starting)
        CaptionState.LISTENING -> HM.Success to stringResource(R.string.captions_state_listening)
        CaptionState.HEARING_SPEECH -> HM.Medium to stringResource(R.string.captions_state_hearing)
    }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).background(color, androidx.compose.foundation.shape.CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}
