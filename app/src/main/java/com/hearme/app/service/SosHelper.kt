package com.hearme.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.hearme.app.HearMeApp
import com.hearme.app.R
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * SOS (FR-11): opens the user's messaging app with a ready message and location.
 * The user taps Send themselves, so HearMe never needs the SEND_SMS permission (spec 8.6).
 */
object SosHelper {
    /** Returns false if no emergency contacts are set up yet. */
    suspend fun open(context: Context, soundLabel: String? = null): Boolean {
        val app = context.applicationContext as HearMeApp
        val contacts = app.db.contacts().getAll()
        if (contacts.isEmpty()) return false
        val loc = currentLocation(context)
        val body = buildString {
            append(
                if (soundLabel != null) context.getString(R.string.sos_message_with_sound, soundLabel)
                else context.getString(R.string.sos_message),
            )
            if (loc != null) {
                append("\n")
                append(context.getString(R.string.sos_location, "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"))
            }
        }
        val numbers = contacts.joinToString(";") { it.phone.filter { c -> c.isDigit() || c == '+' } }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$numbers"))
            .putExtra("sms_body", body)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    fun hasLocationPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
        val fresh = if (Build.VERSION.SDK_INT >= 30) {
            withTimeoutOrNull(5_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    lm.getCurrentLocation(provider, null, context.mainExecutor) { cont.resume(it) }
                }
            }
        } else null
        return fresh ?: runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    }
}
