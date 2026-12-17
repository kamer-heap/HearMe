@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hearme.app.R
import com.hearme.app.data.EmergencyContact
import com.hearme.app.service.SosHelper
import com.hearme.app.ui.appViewModel
import com.hearme.app.ui.components.BigButton
import com.hearme.app.ui.components.ConfirmDialog
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.InfoCard
import com.hearme.app.ui.theme.HM
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(onBack: () -> Unit) {
    val vm = appViewModel { SettingsViewModel(it) }
    val context = LocalContext.current
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<EmergencyContact?>(null) }
    var hasLocation by remember { mutableStateOf(SosHelper.hasLocationPermission(context)) }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLocation = SosHelper.hasLocationPermission(context)
    }

    Column(Modifier.fillMaxSize()) {
        HMTopBar(stringResource(R.string.contacts_title), onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.contacts_intro), style = MaterialTheme.typography.bodyLarge)
            contacts.forEach { c ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HM.CardOutline),
                ) {
                    Row(Modifier.padding(12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(32.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium)
                            Text(c.phone, style = MaterialTheme.typography.bodyLarge)
                        }
                        IconButton(onClick = { toDelete = c }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete_named, c.name))
                        }
                    }
                }
            }
            if (contacts.isEmpty()) InfoCard(stringResource(R.string.contacts_empty), Icons.Filled.Person)
            BigButton(stringResource(R.string.contacts_add), Icons.Filled.PersonAdd, { adding = true })
            Spacer(Modifier.height(8.dp))
            if (!hasLocation) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null)
                            Text(stringResource(R.string.contacts_location_why), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 10.dp))
                        }
                        TextButton(
                            onClick = { locLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.action_allow_location)) }
                    }
                }
            } else {
                InfoCard(stringResource(R.string.contacts_location_on), Icons.Filled.LocationOn)
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.contacts_add)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.contacts_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        phone, { phone = it }, label = { Text(stringResource(R.string.contacts_phone)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("03XX-XXXXXXX") },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.viewModelScope.launch { vm.app.db.contacts().upsert(EmergencyContact(name = name.trim(), phone = phone.trim())) }
                        adding = false
                    },
                    enabled = name.isNotBlank() && phone.count { it.isDigit() } >= 7,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    toDelete?.let { c ->
        ConfirmDialog(
            title = stringResource(R.string.contacts_delete_title, c.name),
            text = stringResource(R.string.contacts_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = { vm.viewModelScope.launch { vm.app.db.contacts().delete(c) }; toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}
