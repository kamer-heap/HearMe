package com.hearme.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.hearme.app.domain.MessageSource
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity

/** Data model from spec 8.5. */
@Entity(tableName = "sound_profiles")
data class SoundProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Key of a built-in sound, or null for a user-trained sound. */
    val builtinKey: String?,
    /** Name typed by the user (custom sounds only). */
    val customName: String? = null,
    val severities: Map<Mode, Severity>,
    val enabled: Boolean = true,
    /** 0..1, higher = alerts more easily. */
    val sensitivity: Float = 0.5f,
    val muteUntil: Long = 0,
    /** One score vector per recorded sample (custom sounds only). Never raw audio. */
    val embeddings: List<FloatArray> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun severityFor(mode: Mode): Severity = severities[mode] ?: Severity.OFF
}

fun SoundProfile.isCustom(): Boolean = builtinKey == null

@Entity(tableName = "alert_events")
data class AlertEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val soundId: Long,
    val label: String,
    val severity: Severity,
    val confidence: Float,
    val possible: Boolean,
    val mode: Mode,
    val timestamp: Long = System.currentTimeMillis(),
    val dismissedAt: Long? = null,
    /** "correct" / "wrong" (FR-13). */
    val userFeedback: String? = null,
    val isTest: Boolean = false,
)

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val source: MessageSource,
    val text: String,
    /** "them" for captions, "me" for typed/signed replies. */
    val speakerLabel: String,
    val confidence: Float? = null,
)

@Entity(tableName = "emergency_contacts")
data class EmergencyContact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
)

/** Legacy (v1.0–1.1 Sign mode, removed in v1.2). Kept so the Room schema is unchanged. */
@Entity(tableName = "sign_templates")
data class SignTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val samples: List<FloatArray>,
)
