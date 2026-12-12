package com.hearme.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.hearme.app.data.UserPreferences
import com.hearme.app.service.ListeningError
import com.hearme.app.service.ListeningState
import com.hearme.app.service.ListeningStatus
import com.hearme.app.service.SoundMonitorService
import com.hearme.app.ui.MainNav
import com.hearme.app.ui.onboarding.OnboardingScreen
import com.hearme.app.ui.theme.HearMeTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val app get() = application as HearMeApp
    private var pendingStart = false
    /** Route to open from an intent (for example "contacts" when SOS has no contacts yet). */
    val pendingRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val prefs: UserPreferences? by app.settings.prefs.collectAsStateWithLifecycle(initialValue = null)
            val p = prefs ?: return@setContent // DataStore loads in a few ms; avoid flashing onboarding
            HearMeTheme(theme = p.theme, textScale = p.textScale) {
                if (!p.onboardingDone) {
                    OnboardingScreen(onFinished = { start -> if (start) startListening(this@MainActivity) })
                } else {
                    MainNav(pendingRoute = pendingRoute)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_START_LISTENING) pendingStart = true
        intent?.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val p = app.settings.current()
            val status = ListeningState.status.value
            val stopped = status == ListeningStatus.Off ||
                (status is ListeningStatus.Error && status.reason == ListeningError.STOPPED)
            // The app is visible now, so Android allows (re)starting microphone listening.
            if (pendingStart || (p.onboardingDone && p.listeningWanted && stopped)) {
                pendingStart = false
                if (hasMic(this@MainActivity)) startListening(this@MainActivity)
            }
        }
    }

    companion object {
        const val ACTION_START_LISTENING = "com.hearme.action.START_LISTENING"
        const val EXTRA_ROUTE = "route"

        fun hasMic(context: Context) =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        fun startListening(context: Context) {
            val app = context.applicationContext as HearMeApp
            app.appScope.launch { app.settings.setListeningWanted(true) }
            SoundMonitorService.send(context, SoundMonitorService.ACTION_START)
        }

        fun stopListening(context: Context) {
            val app = context.applicationContext as HearMeApp
            app.appScope.launch { app.settings.setListeningWanted(false) }
            if (ListeningState.status.value is ListeningStatus.Error) ListeningState.set(ListeningStatus.Off)
            else SoundMonitorService.send(context, SoundMonitorService.ACTION_STOP)
            app.dispatcher.clearProblem()
        }
    }
}
