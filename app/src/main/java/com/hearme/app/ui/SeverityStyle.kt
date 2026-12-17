package com.hearme.app.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import com.hearme.app.R
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity
import com.hearme.app.ui.theme.HM

/** DP2: severity = colour + icon + text label + vibration pattern, the same everywhere. */
fun severityColor(s: Severity): Color = when (s) {
    Severity.CRITICAL -> HM.CriticalAlert
    Severity.HIGH -> HM.HighAlert
    Severity.MEDIUM -> HM.MediumAlert
    Severity.LOW -> HM.Low
    Severity.OFF -> HM.Off
}

fun severityArgb(s: Severity): Int = severityColor(s).toArgb()

fun severityIcon(s: Severity): ImageVector = when (s) {
    Severity.CRITICAL -> Icons.Filled.Warning
    Severity.HIGH -> Icons.Filled.NotificationsActive
    Severity.MEDIUM -> Icons.Filled.Info
    Severity.LOW -> Icons.Filled.FiberManualRecord
    Severity.OFF -> Icons.Filled.NotificationsOff
}

@StringRes
fun severityLabel(s: Severity): Int = when (s) {
    Severity.CRITICAL -> R.string.sev_critical
    Severity.HIGH -> R.string.sev_high
    Severity.MEDIUM -> R.string.sev_medium
    Severity.LOW -> R.string.sev_low
    Severity.OFF -> R.string.sev_off
}

@StringRes
fun severityHint(s: Severity): Int = when (s) {
    Severity.CRITICAL -> R.string.sev_critical_hint
    Severity.HIGH -> R.string.sev_high_hint
    Severity.MEDIUM -> R.string.sev_medium_hint
    Severity.LOW -> R.string.sev_low_hint
    Severity.OFF -> R.string.sev_off_hint
}

fun modeIcon(m: Mode): ImageVector = when (m) {
    Mode.HOME -> Icons.Filled.Home
    Mode.ROAD -> Icons.Filled.DirectionsCar
    Mode.CLASS -> Icons.Filled.School
    Mode.HOSPITAL -> Icons.Filled.LocalHospital
}

@StringRes
fun modeLabel(m: Mode): Int = when (m) {
    Mode.HOME -> R.string.mode_home
    Mode.ROAD -> R.string.mode_road
    Mode.CLASS -> R.string.mode_class
    Mode.HOSPITAL -> R.string.mode_hospital
}

@StringRes
fun modeHint(m: Mode): Int = when (m) {
    Mode.HOME -> R.string.mode_home_hint
    Mode.ROAD -> R.string.mode_road_hint
    Mode.CLASS -> R.string.mode_class_hint
    Mode.HOSPITAL -> R.string.mode_hospital_hint
}
