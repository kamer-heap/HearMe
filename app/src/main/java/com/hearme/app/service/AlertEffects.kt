package com.hearme.app.service

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.hearme.app.domain.Severity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The ONE controller for alert vibration and camera-light blinking (there is a single instance in
 * HearMeApp, so two alerts can never run two controllers at the same time; a new alert replaces
 * the old one).
 *
 * Fixes compared with version 1.0:
 *  - Each vibration cycle is started by a loop we control, instead of an Android "repeat index".
 *    Stopping cancels the loop AND the vibrator, so vibration can never run on after dismissal,
 *    and Critical has a hard time cap.
 *  - Full strength amplitude where the motor supports it (short default-strength pulses were easy
 *    to miss on some phones).
 *  - USAGE_ALARM attributes: alarm vibration is still delivered when the phone is on silent or
 *    when "notification vibration" is turned off (on Android 13+ via VibrationAttributes).
 *  - Torch blinks 0.5 s on / 0.5 s off. Version 1.0 toggled every 0.25 s for only 2-4 times in a
 *    test; many torches take 100-300 ms to react, so the blinks merged into one short light.
 *    Critical now blinks until dismissed (with the same cap).
 *  - hasVibrator()/flash hardware are checked, so Settings can say when a phone lacks them.
 */
class AlertEffects(context: Context, private val scope: CoroutineScope) {
    private val app = context.applicationContext

    private val vibrator: Vibrator? by lazy {
        val v = if (Build.VERSION.SDK_INT >= 31) app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") app.getSystemService(Vibrator::class.java)
        v?.takeIf { it.hasVibrator() }
    }
    private val cameraManager: CameraManager? by lazy { app.getSystemService(CameraManager::class.java) }
    private val torchId: String? by lazy {
        val cm = cameraManager ?: return@lazy null
        runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val ch = cm.getCameraCharacteristics(id)
                ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    }

    val hasVibrator: Boolean get() = vibrator != null
    val hasFlash: Boolean get() = torchId != null

    private val lock = Any()
    private var job: Job? = null
    @Volatile private var torchOn = false

    /** Starts the effects for [severity], replacing any running ones. */
    fun start(severity: Severity, vibrate: Boolean, flash: Boolean) {
        synchronized(lock) {
            val old = job
            job = scope.launch(Dispatchers.Default) {
                // Wait until the previous alert's effects have fully stopped, so its clean-up
                // cannot cancel the vibration we are about to start.
                old?.cancelAndJoin()
                try {
                    val vibJob = if (vibrate && severity.vibrationCycles != 0 && severity.vibration.isNotEmpty()) launch { vibrateLoop(severity) } else null
                    val flashJob = if (flash && severity.flashes != 0) launch { blinkLoop(severity) } else null
                    vibJob?.join()
                    flashJob?.join()
                } finally {
                    withContext(NonCancellable) { hardStop() }
                }
            }
        }
    }

    /** Stops vibration and light immediately (alert dismissed, monitoring stopped, app closing). */
    fun stop() {
        synchronized(lock) {
            job?.cancel()
            job = null
        }
        hardStop()
    }

    private fun hardStop() {
        runCatching { vibrator?.cancel() }
        setTorch(false)
    }

    private suspend fun vibrateLoop(sev: Severity) {
        val v = vibrator ?: return
        val cycleMs = sev.vibration.sum()
        val started = System.currentTimeMillis()
        var done = 0
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            if (sev.vibrationCycles in 1..done) break
            if (sev.vibrationCycles < 0 && System.currentTimeMillis() - started > Severity.CRITICAL_MAX_MS) break
            vibrateOnce(v, sev.vibration)
            delay(cycleMs)
            done++
        }
        runCatching { v.cancel() }
    }

    private fun vibrateOnce(v: Vibrator, timings: LongArray) {
        val effect = if (v.hasAmplitudeControl()) {
            // even index = pause (0), odd index = buzz at full strength
            val amps = IntArray(timings.size) { i -> if (i % 2 == 1) 255 else 0 }
            VibrationEffect.createWaveform(timings, amps, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        }
    }

    private suspend fun blinkLoop(sev: Severity) {
        if (torchId == null) return
        val started = System.currentTimeMillis()
        var done = 0
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            if (sev.flashes in 1..done) break
            if (sev.flashes < 0 && System.currentTimeMillis() - started > Severity.CRITICAL_MAX_MS) break
            if (!setTorch(true)) return // camera busy (for example Sign mode) or no permission
            delay(BLINK_ON_MS)
            setTorch(false)
            delay(BLINK_OFF_MS)
            done++
        }
    }

    /** Returns false if the torch could not be switched (camera in use, no flash). */
    private fun setTorch(on: Boolean): Boolean {
        val id = torchId ?: return false
        if (!on && !torchOn) return true
        return runCatching {
            cameraManager?.setTorchMode(id, on)
            torchOn = on
            true
        }.getOrDefault(false)
    }

    companion object {
        const val BLINK_ON_MS = 500L
        const val BLINK_OFF_MS = 500L
    }
}
