package com.hearme.app

import android.app.Application
import com.hearme.app.data.HearMeDatabase
import com.hearme.app.data.SettingsRepository
import com.hearme.app.data.SoundProfile
import com.hearme.app.domain.BuiltInSounds
import com.hearme.app.ml.SignEngine
import com.hearme.app.ml.SoundEngine
import com.hearme.app.service.AlertDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Simple manual dependency container (the spec suggests Hilt; manual wiring keeps the
 * student project small and easy to read, and can be swapped for Hilt later).
 */
class HearMeApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db by lazy { HearMeDatabase.create(this) }
    val settings by lazy { SettingsRepository(this) }
    val soundEngine by lazy { SoundEngine(this) }
    val signEngine by lazy { SignEngine(this) }
    val dispatcher by lazy { AlertDispatcher(this, settings, appScope) }

    override fun onCreate() {
        super.onCreate()
        dispatcher.createChannels()
        appScope.launch {
            seedBuiltInSounds()
            autoDeleteOldHistory()
        }
    }

    private suspend fun seedBuiltInSounds() {
        val dao = db.sounds()
        val existing = dao.getAll().mapNotNull { it.builtinKey }.toSet()
        val missing = BuiltInSounds.all.filter { it.key !in existing }
        if (missing.isNotEmpty()) {
            dao.insertAll(missing.map { SoundProfile(builtinKey = it.key, severities = it.defaults) })
        }
    }

    private suspend fun autoDeleteOldHistory() {
        val days = settings.current().autoDeleteDays
        if (days <= 0) return
        val before = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        db.alerts().deleteOlderThan(before)
        db.messages().deleteOlderThan(before)
    }
}
