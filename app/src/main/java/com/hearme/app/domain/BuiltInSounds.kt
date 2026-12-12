package com.hearme.app.domain

import androidx.annotation.StringRes
import com.hearme.app.R
import com.hearme.app.domain.Mode.CLASS
import com.hearme.app.domain.Mode.HOME
import com.hearme.app.domain.Mode.HOSPITAL
import com.hearme.app.domain.Mode.ROAD
import com.hearme.app.domain.Severity.CRITICAL
import com.hearme.app.domain.Severity.HIGH
import com.hearme.app.domain.Severity.LOW
import com.hearme.app.domain.Severity.MEDIUM
import com.hearme.app.domain.Severity.OFF

/**
 * Built-in sound classes, mapped to YAMNet (AudioSet) display names.
 *
 * Each YAMNet label belongs to ONE sound only, with a weight (0..1) for how strongly that label
 * means this sound. Earlier versions shared labels between sounds (for example "Beep, bleep" was
 * an alarm-clock label although smoke alarms beep) and gave every label full weight; together with
 * independent thresholds that let the wrong sound win (see SoundDetector).
 *
 * [safetyCritical] sounds win close calls (SoundDetector "safety bias"): a missed fire alarm is
 * worse than a false one.
 *
 * Default severities per mode come from the table in spec section 6.4; the user can change every
 * cell on the Sounds screen. Keys must never change: they link to saved user settings.
 */
data class BuiltInSound(
    val key: String,
    @StringRes val nameRes: Int,
    val labels: Map<String, Float>,
    val defaults: Map<Mode, Severity>,
    val safetyCritical: Boolean = false,
) {
    /** Kept for older code paths: the label names only. */
    val yamnetLabels: List<String> get() = labels.keys.toList()
}

object BuiltInSounds {
    val all = listOf(
        BuiltInSound(
            "fire_alarm", R.string.sound_fire_alarm,
            mapOf(
                "Smoke detector, smoke alarm" to 1.0f,
                "Fire alarm" to 1.0f,
                "Alarm" to 0.85f,
                "Buzzer" to 0.7f,
                "Beep, bleep" to 0.6f,
            ),
            mapOf(HOME to CRITICAL, ROAD to CRITICAL, CLASS to CRITICAL, HOSPITAL to CRITICAL),
            safetyCritical = true,
        ),
        BuiltInSound(
            "siren", R.string.sound_siren,
            mapOf(
                "Siren" to 1.0f,
                "Civil defense siren" to 1.0f,
                "Police car (siren)" to 1.0f,
                "Ambulance (siren)" to 1.0f,
                "Fire engine, fire truck (siren)" to 1.0f,
                "Emergency vehicle" to 0.9f,
            ),
            mapOf(HOME to MEDIUM, ROAD to CRITICAL, CLASS to MEDIUM, HOSPITAL to MEDIUM),
            safetyCritical = true,
        ),
        BuiltInSound(
            "car_horn", R.string.sound_car_horn,
            mapOf(
                "Vehicle horn, car horn, honking" to 1.0f,
                "Air horn, truck horn" to 1.0f,
                "Car alarm" to 0.9f,
                "Toot" to 0.8f,
            ),
            mapOf(HOME to LOW, ROAD to HIGH, CLASS to LOW, HOSPITAL to LOW),
        ),
        BuiltInSound(
            "doorbell", R.string.sound_doorbell,
            mapOf("Doorbell" to 1.0f, "Ding-dong" to 1.0f),
            mapOf(HOME to HIGH, ROAD to OFF, CLASS to LOW, HOSPITAL to OFF),
        ),
        BuiltInSound(
            "door_knock", R.string.sound_door_knock,
            mapOf("Knock" to 1.0f),
            mapOf(HOME to HIGH, ROAD to OFF, CLASS to LOW, HOSPITAL to OFF),
        ),
        BuiltInSound(
            "baby_cry", R.string.sound_baby_cry,
            mapOf("Baby cry, infant cry" to 1.0f),
            mapOf(HOME to HIGH, ROAD to LOW, CLASS to OFF, HOSPITAL to MEDIUM),
        ),
        BuiltInSound(
            "phone_ring", R.string.sound_phone_ring,
            mapOf(
                "Telephone bell ringing" to 1.0f,
                "Ringtone" to 1.0f,
                "Telephone" to 0.8f,
                "Telephone dialing, DTMF" to 0.5f,
            ),
            mapOf(HOME to MEDIUM, ROAD to LOW, CLASS to LOW, HOSPITAL to MEDIUM),
        ),
        BuiltInSound(
            "alarm_clock", R.string.sound_alarm_clock,
            mapOf("Alarm clock" to 1.0f),
            mapOf(HOME to MEDIUM, ROAD to LOW, CLASS to LOW, HOSPITAL to MEDIUM),
        ),
        BuiltInSound(
            "glass_break", R.string.sound_glass_break,
            mapOf("Shatter" to 1.0f, "Glass" to 0.6f),
            mapOf(HOME to HIGH, ROAD to LOW, CLASS to LOW, HOSPITAL to LOW),
        ),
        BuiltInSound(
            "water_running", R.string.sound_water,
            mapOf(
                "Water tap, faucet" to 1.0f,
                "Sink (filling or washing)" to 1.0f,
                "Bathtub (filling or washing)" to 1.0f,
            ),
            mapOf(HOME to LOW, ROAD to OFF, CLASS to OFF, HOSPITAL to OFF),
        ),
    )

    fun byKey(key: String?): BuiltInSound? = all.firstOrNull { it.key == key }

    /** Every YAMNet label HearMe listens for (used to check the model's label list). */
    val allLabels: Set<String> get() = all.flatMap { it.labels.keys }.toSet()

    /** Custom sounds default to High in every mode (spec 6.4). */
    val customDefaults: Map<Mode, Severity> = Mode.entries.associateWith { HIGH }
}
