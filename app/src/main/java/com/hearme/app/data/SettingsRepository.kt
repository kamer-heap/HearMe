package com.hearme.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hearme.app.domain.Mode
import com.hearme.app.domain.ThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** UserPreferences from spec 8.5 (language itself is handled by AppCompat per-app locales). */
data class UserPreferences(
    val onboardingDone: Boolean = false,
    val textScale: Float = 1f,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val vibrationEnabled: Boolean = true,
    val flashEnabled: Boolean = true,
    val cloudCaptionsEnabled: Boolean = false,
    val autoDeleteDays: Int = 30,
    val mode: Mode = Mode.HOME,
    /** What the user asked for. If true but the service is not running, we tell them (DP8). */
    val listeningWanted: Boolean = false,
    val pausedUntil: Long = 0,
    /**
     * Caption language. Until the user picks one it follows the app/phone language
     * (version 1.0 always started in Urdu, which most phones cannot recognise offline).
     */
    val captionLanguage: String = defaultCaptionLanguage(),
    val captionTextSp: Int = 22,
    val ttsSpeed: Float = 1f,
    val quickPhrases: List<String> = emptyList(),
    /** Raise quiet (distant) sounds before analysis. New in 1.1, on by default. */
    val boostQuietSounds: Boolean = true,
)

fun defaultCaptionLanguage(): String {
    val app = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
    val lang = if (!app.isEmpty) app[0]?.language else java.util.Locale.getDefault().language
    return if (lang == "ur") "ur-PK" else "en-US"
}

class SettingsRepository(private val context: Context) {
    private object K {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val textScale = floatPreferencesKey("text_scale")
        val theme = stringPreferencesKey("theme")
        val vibration = booleanPreferencesKey("vibration")
        val flash = booleanPreferencesKey("flash")
        val cloud = booleanPreferencesKey("cloud_captions")
        val autoDelete = intPreferencesKey("auto_delete_days")
        val mode = stringPreferencesKey("mode")
        val listening = booleanPreferencesKey("listening_wanted")
        val pausedUntil = longPreferencesKey("paused_until")
        val captionLang = stringPreferencesKey("caption_lang")
        val captionSize = intPreferencesKey("caption_size")
        val ttsSpeed = floatPreferencesKey("tts_speed")
        val phrases = stringPreferencesKey("quick_phrases")
        val boost = booleanPreferencesKey("boost_quiet_sounds")
    }

    val prefs: Flow<UserPreferences> = context.dataStore.data.map { it.toPrefs() }

    suspend fun current(): UserPreferences = prefs.first()

    private fun Preferences.toPrefs() = UserPreferences(
        onboardingDone = this[K.onboarding] ?: false,
        textScale = this[K.textScale] ?: 1f,
        theme = this[K.theme]?.let { runCatching { ThemeChoice.valueOf(it) }.getOrNull() } ?: ThemeChoice.SYSTEM,
        vibrationEnabled = this[K.vibration] ?: true,
        flashEnabled = this[K.flash] ?: true,
        cloudCaptionsEnabled = this[K.cloud] ?: false,
        autoDeleteDays = this[K.autoDelete] ?: 30,
        mode = this[K.mode]?.let { runCatching { Mode.valueOf(it) }.getOrNull() } ?: Mode.HOME,
        listeningWanted = this[K.listening] ?: false,
        pausedUntil = this[K.pausedUntil] ?: 0L,
        captionLanguage = this[K.captionLang] ?: defaultCaptionLanguage(),
        captionTextSp = this[K.captionSize] ?: 22,
        ttsSpeed = this[K.ttsSpeed] ?: 1f,
        quickPhrases = this[K.phrases]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
        boostQuietSounds = this[K.boost] ?: true,
    )

    suspend fun setOnboardingDone(v: Boolean) = context.dataStore.edit { it[K.onboarding] = v }
    suspend fun setTextScale(v: Float) = context.dataStore.edit { it[K.textScale] = v.coerceIn(0.85f, 2f) }
    suspend fun setTheme(v: ThemeChoice) = context.dataStore.edit { it[K.theme] = v.name }
    suspend fun setVibration(v: Boolean) = context.dataStore.edit { it[K.vibration] = v }
    suspend fun setFlash(v: Boolean) = context.dataStore.edit { it[K.flash] = v }
    suspend fun setCloudCaptions(v: Boolean) = context.dataStore.edit { it[K.cloud] = v }
    suspend fun setAutoDeleteDays(v: Int) = context.dataStore.edit { it[K.autoDelete] = v }
    suspend fun setMode(v: Mode) = context.dataStore.edit { it[K.mode] = v.name }
    suspend fun setListeningWanted(v: Boolean) = context.dataStore.edit { it[K.listening] = v }
    suspend fun setPausedUntil(v: Long) = context.dataStore.edit { it[K.pausedUntil] = v }
    suspend fun setCaptionLanguage(v: String) = context.dataStore.edit { it[K.captionLang] = v }
    suspend fun setCaptionTextSp(v: Int) = context.dataStore.edit { it[K.captionSize] = v.coerceIn(16, 40) }
    suspend fun setTtsSpeed(v: Float) = context.dataStore.edit { it[K.ttsSpeed] = v }
    suspend fun setQuickPhrases(v: List<String>) =
        context.dataStore.edit { it[K.phrases] = v.joinToString("\n") }

    suspend fun setBoostQuietSounds(v: Boolean) = context.dataStore.edit { it[K.boost] = v }

    suspend fun clearAll() = context.dataStore.edit { it.clear() }
}
