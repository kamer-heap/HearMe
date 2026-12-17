@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hearme.app.R
import com.hearme.app.domain.Severity
import com.hearme.app.ui.components.HMTopBar
import com.hearme.app.ui.components.SectionHeader
import com.hearme.app.ui.severityColor
import com.hearme.app.ui.severityHint
import com.hearme.app.ui.severityIcon
import com.hearme.app.ui.severityLabel
import com.hearme.app.ui.theme.HM

/** Short illustrated help (heuristic 10): what each alert looks and feels like, and quick answers. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        HMTopBar(stringResource(R.string.help_title), onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.help_intro), style = MaterialTheme.typography.bodyLarge)
            SectionHeader(stringResource(R.string.help_alerts))
            listOf(
                Severity.CRITICAL to R.string.help_feel_critical,
                Severity.HIGH to R.string.help_feel_high,
                Severity.MEDIUM to R.string.help_feel_medium,
                Severity.LOW to R.string.help_feel_low,
            ).forEach { (s, feel) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HM.CardOutline),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).background(severityColor(s), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(severityIcon(s), contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(stringResource(severityLabel(s)), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(severityHint(s)), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(feel), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            SectionHeader(stringResource(R.string.help_faq))
            listOf(
                R.string.help_q1 to R.string.help_a1,
                R.string.help_q2 to R.string.help_a2,
                R.string.help_q3 to R.string.help_a3,
                R.string.help_q4 to R.string.help_a4,
                R.string.help_q5 to R.string.help_a5,
            ).forEach { (q, a) ->
                Text(stringResource(q), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(a), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.size(4.dp))
            }
        }
    }
}
