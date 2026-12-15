/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.diagnostics

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A stream's track record over a set of sessions, boiled down to the numbers that predict buffering. */
data class HealthSummary(
    val sessions: Int,
    val watchedMillis: Long,
    val stallCount: Int,
    val stallMillis: Long,
    val reconnects: Int,
    val fatalErrors: Int,
    /** Sessions that never produced a picture. */
    val failedStarts: Int,
    /** Mean request-to-first-frame over the sessions that did start; -1 when none did. */
    val avgStartupMillis: Long,
    val backwardJumps: Int,
) {
    private val hours: Double get() = max(watchedMillis, MIN_WATCH_FOR_RATE_MILLIS) / 3_600_000.0

    val stallsPerHour: Double get() = stallCount / hours
    val reconnectsPerHour: Double get() = reconnects / hours

    /** Seconds of spinner for every hour on screen. */
    val stallSecondsPerHour: Double get() = stallMillis / 1000.0 / hours

    /** Fraction of on-screen time spent staring at a spinner. */
    val stallRatio: Double
        get() = if (watchedMillis <= 0) 0.0 else stallMillis.toDouble() / watchedMillis

    /** Whether there is enough viewing behind these numbers to trust them over a guess. */
    val confident: Boolean get() = watchedMillis >= CONFIDENT_WATCH_MILLIS || failedStarts >= 2

    /**
     * 0–100, higher is better. Each failure mode has a capped penalty so that one kind of
     * trouble cannot hide another: a stream that never stalls but is dropped by the provider every
     * ten minutes still scores badly.
     */
    fun score(): Int {
        if (sessions == 0) return NEUTRAL_SCORE
        var score = 100.0
        score -= min(35.0, stallsPerHour * 3.5)
        score -= min(25.0, stallRatio * 500.0)
        score -= min(20.0, reconnectsPerHour * 5.0)
        score -= 45.0 * failedStarts / sessions
        if (avgStartupMillis > SLOW_START_MILLIS) {
            score -= min(10.0, (avgStartupMillis - SLOW_START_MILLIS) / 600.0)
        }
        return score.roundToInt().coerceIn(0, 100)
    }

    companion object {
        /** What an unmeasured stream is assumed to be worth: decent, but below anything proven good. */
        const val NEUTRAL_SCORE = 65
        private const val MIN_WATCH_FOR_RATE_MILLIS = 5 * 60_000L
        private const val CONFIDENT_WATCH_MILLIS = 2 * 60_000L
        private const val SLOW_START_MILLIS = 3_000L

        val EMPTY = HealthSummary(0, 0, 0, 0, 0, 0, 0, -1, 0)

        fun of(sessions: List<StreamSession>): HealthSummary {
            if (sessions.isEmpty()) return EMPTY
            val started = sessions.filter { it.startupMillis >= 0 }
            return HealthSummary(
                sessions = sessions.size,
                watchedMillis = sessions.sumOf { it.watchedMillis },
                stallCount = sessions.sumOf { it.stallCount },
                stallMillis = sessions.sumOf { it.stallMillis },
                reconnects = sessions.sumOf { it.reconnects },
                fatalErrors = sessions.sumOf { it.fatalErrors },
                failedStarts = sessions.size - started.size,
                avgStartupMillis = if (started.isEmpty()) -1 else started.sumOf { it.startupMillis } / started.size,
                backwardJumps = sessions.sumOf { it.backwardJumps },
            )
        }
    }
}

enum class HealthGrade { GOOD, FAIR, POOR }

fun gradeOf(score: Int): HealthGrade = when {
    score >= 80 -> HealthGrade.GOOD
    score >= 55 -> HealthGrade.FAIR
    else -> HealthGrade.POOR
}
