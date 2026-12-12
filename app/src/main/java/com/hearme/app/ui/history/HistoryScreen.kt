@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hearme.app.HearMeApp
import com.hearme.app.R
import com.hearme.app.data.AlertEvent
import com.hearme.app.data.Message
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.ConfirmDialog
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.home.AlertRow
import com.hearme.app.ui.timeAgo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(private val app: HearMeApp) : ViewModel() {
    val alerts = app.db.alerts().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val messages = app.db.messages().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun delete(e: AlertEvent) = viewModelScope.launch { app.db.alerts().delete(e) }
    fun restore(e: AlertEvent) = viewModelScope.launch { app.db.alerts().insert(e) }
    fun delete(m: Message) = viewModelScope.launch { app.db.messages().delete(m) }
    fun restore(m: Message) = viewModelScope.launch { app.db.messages().insert(m) }
    fun deleteAll() = viewModelScope.launch { app.db.alerts().deleteAll(); app.db.messages().deleteAll() }
}

private sealed interface Item {
    val time: Long
}

private data class A(val e: AlertEvent) : Item {
    override val time: Long
        get() = e.timestamp
}

private data class M(val m: Message) : Item {
    override val time: Long
        get() = m.timestamp
}

/** Searchable history of alerts and conversations, with delete + undo (FR-12). */
@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val vm = appViewModel { HistoryViewModel(it) }
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 all, 1 alerts, 2 conversations
    var confirmAll by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMsg = stringResource(R.string.history_deleted)
    val undo = stringResource(R.string.action_undo)

    val q = query.trim().lowercase()
    val alertItems: List<Item> =
        if (filter == 2) emptyList() else alerts.filter { e -> q.isEmpty() || e.label.lowercase().contains(q) }.map { e -> A(e) }
    val messageItems: List<Item> =
        if (filter == 1) emptyList() else messages.filter { m -> q.isEmpty() || m.text.lowercase().contains(q) }.map { m -> M(m) }
    val items = (alertItems + messageItems).sortedByDescending { it.time }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            HMTopBar(stringResource(R.string.history_title), onBack = onBack, actions = {
                IconButton(onClick = { confirmAll = true }, modifier = Modifier.size(48.dp), enabled = alerts.isNotEmpty() || messages.isNotEmpty()) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = stringResource(R.string.history_delete_all))
                }
            })
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.history_search)) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(R.string.history_all, R.string.history_alerts, R.string.history_conversations).forEachIndexed { i, l ->
                    FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(stringResource(l)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            if (items.isEmpty()) {
                Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 24.dp))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { if (it is A) "a${it.e.id}" else "m${(it as M).m.id}" }) { item ->
                    when (item) {
                        is A -> AlertRow(item.e) {
                            IconButton(onClick = {
                                vm.delete(item.e)
                                scope.launch { if (snackbar.showSnackbar(deletedMsg, undo, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.restore(item.e) }
                            }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete)) }
                        }
                        is M -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(if (item.m.speakerLabel == "me") R.string.speaker_me else R.string.speaker_other) + " · " + timeAgo(item.m.timestamp),
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(item.m.text, style = MaterialTheme.typography.bodyLarge)
                                }
                                IconButton(onClick = {
                                    vm.delete(item.m)
                                    scope.launch { if (snackbar.showSnackbar(deletedMsg, undo, withDismissAction = true) == SnackbarResult.ActionPerformed) vm.restore(item.m) }
                                }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete)) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmAll) {
        ConfirmDialog(
            title = stringResource(R.string.history_delete_all),
            text = stringResource(R.string.history_delete_all_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = { vm.deleteAll(); confirmAll = false },
            onDismiss = { confirmAll = false },
        )
    }
}
