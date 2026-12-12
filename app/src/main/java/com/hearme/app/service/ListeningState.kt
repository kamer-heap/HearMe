package com.hearme.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ListeningError {
    MIC_PERMISSION,
    MODEL_MISSING,
    MIC_BUSY,
    STOPPED,
    /** Microphone delivers only silence: Android gave it to another app (call, recorder...). */
    MIC_SILENCED,
}

/** Live status of background listening, shared by the service and the UI (heuristic 1). */
sealed interface ListeningStatus {
    data object Off : ListeningStatus
    /** Service is up, microphone or model not confirmed yet. Never shown as "Listening". */
    data object Starting : ListeningStatus
    /** Only set after a real audio window was analysed by the model. */
    data object On : ListeningStatus
    /** Paused by the user until a time, or while captions/recording use the mic. */
    data class Paused(val until: Long, val byCaptions: Boolean = false) : ListeningStatus
    data class Error(val reason: ListeningError) : ListeningStatus
}

/** What the model heard in the latest window (Sound check screen). */
data class HeardSnapshot(
    val top: List<Pair<String, Float>> = emptyList(),
    /** Smoothed score per built-in sound key. */
    val sounds: Map<String, Float> = emptyMap(),
    val winner: String? = null,
    val ambiguous: Boolean = false,
    val time: Long = 0,
)

object ListeningState {
    private val _status = MutableStateFlow<ListeningStatus>(ListeningStatus.Off)
    val status: StateFlow<ListeningStatus> = _status.asStateFlow()

    /** Name of the last sound that produced an alert. */
    private val _lastHeard = MutableStateFlow<String?>(null)
    val lastHeard: StateFlow<String?> = _lastHeard.asStateFlow()

    /** Microphone level in dBFS, updated every 0.5 s while listening (-120 when not listening). */
    private val _level = MutableStateFlow(-120f)
    val level: StateFlow<Float> = _level.asStateFlow()

    private val _snapshot = MutableStateFlow(HeardSnapshot())
    val snapshot: StateFlow<HeardSnapshot> = _snapshot.asStateFlow()

    /** Microphone set-up in use, e.g. "unprocessed, 16 kHz, float". */
    private val _mic = MutableStateFlow("-")
    val mic: StateFlow<String> = _mic.asStateFlow()

    internal fun set(s: ListeningStatus) {
        _status.value = s
        if (s !is ListeningStatus.On && s !is ListeningStatus.Starting) _level.value = -120f
    }
    internal fun heard(label: String?) { _lastHeard.value = label }
    internal fun level(db: Float) { _level.value = db }
    internal fun snapshot(s: HeardSnapshot) { _snapshot.value = s }
    internal fun mic(desc: String) { _mic.value = desc }

    val isActive: Boolean
        get() = _status.value.let { it == ListeningStatus.On || it == ListeningStatus.Starting || it is ListeningStatus.Paused }
}
