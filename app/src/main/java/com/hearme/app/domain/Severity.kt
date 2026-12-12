package com.hearme.app.domain

/**
 * Four alert tiers (spec 6.4) plus OFF. Vibration and flashing differ per tier so a user can tell
 * severity without looking at the screen (DP2 redundant encoding).
 *
 * [vibration] is ONE cycle: wait, on, off, on, ... (ms). The cycle ends with its pause.
 *  - Critical: 3 long buzzes, repeated until dismissed (safety cap: [CRITICAL_MAX_MS]).
 *  - High: 2 medium buzzes, 3 cycles (about 6 s).
 *  - Medium: 2 short taps, once.
 * [vibrationCycles] and [flashes]: -1 = repeat until the alert is dismissed.
 * Flashes blink the camera light 0.5 s on / 0.5 s off (1 per second, below the 3-per-second
 * seizure limit, DP5) and are long enough to be visible on slow torch hardware.
 */
enum class Severity(val vibration: LongArray, val rank: Int, val vibrationCycles: Int, val flashes: Int) {
    CRITICAL(longArrayOf(0, 900, 250, 900, 250, 900, 900), 4, -1, -1),
    HIGH(longArrayOf(0, 450, 250, 450, 1000), 3, 3, 4),
    MEDIUM(longArrayOf(0, 180, 180, 180, 400), 2, 1, 2),
    LOW(longArrayOf(), 1, 0, 0),
    OFF(longArrayOf(), 0, 0, 0);

    val alerts: Boolean get() = rank >= MEDIUM.rank

    companion object {
        /** Critical effects stop on their own after this long, even if nobody dismisses them. */
        const val CRITICAL_MAX_MS = 3 * 60_000L

        /** Order shown in pickers. */
        val pickable = listOf(CRITICAL, HIGH, MEDIUM, LOW, OFF)
    }
}

enum class Mode { HOME, ROAD, CLASS, HOSPITAL }

/** SIGN is no longer produced (sign mode removed) but stays so old history rows still load. */
enum class MessageSource { SPEECH, TYPED, SIGN }

enum class ThemeChoice { SYSTEM, LIGHT, DARK, HIGH_CONTRAST }
