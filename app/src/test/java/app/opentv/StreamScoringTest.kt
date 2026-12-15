/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv

import app.opentv.diagnostics.DiagnosticsVerdict
import app.opentv.diagnostics.HealthGrade
import app.opentv.diagnostics.HealthSummary
import app.opentv.diagnostics.StreamSession
import app.opentv.diagnostics.gradeOf
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StreamScoringTest {

    private fun session(
        channelId: Long = 1,
        sourceId: Long = 1,
        watchedMinutes: Int = 30,
        startupMillis: Long = 1_500,
        stalls: Int = 0,
        stallMillis: Long = 0,
        reconnects: Int = 0,
        gaps: Int = 0,
        vpn: Boolean = false,
    ) = StreamSession(
        channelId = channelId, sourceId = sourceId, groupKey = "discovery", channelName = "Discovery",
        host = "example.test", container = "ts", startedAtMillis = 0, watchedMillis = watchedMinutes * 60_000L,
        startupMillis = startupMillis, stallCount = stalls, stallMillis = stallMillis, reconnects = reconnects,
        loadErrors = 0, fatalErrors = 0, streamGaps = gaps, vpn = vpn,
    )

    @Test
    fun `a clean hour scores as healthy`() {
        val summary = HealthSummary.of(listOf(session(watchedMinutes = 60)))
        assertThat(summary.score()).isEqualTo(100)
        assertThat(gradeOf(summary.score())).isEqualTo(HealthGrade.GOOD)
        assertThat(summary.confident).isTrue()
    }

    @Test
    fun `nothing measured is neutral and not trusted`() {
        assertThat(HealthSummary.EMPTY.score()).isEqualTo(HealthSummary.NEUTRAL_SCORE)
        assertThat(HealthSummary.EMPTY.confident).isFalse()
    }

    @Test
    fun `constant buffering scores as poor`() {
        val summary = HealthSummary.of(listOf(session(stalls = 12, stallMillis = 120_000, reconnects = 4)))
        assertThat(gradeOf(summary.score())).isEqualTo(HealthGrade.POOR)
    }

    @Test
    fun `provider drops alone pull a stall-free stream down`() {
        val clean = HealthSummary.of(listOf(session()))
        val dropped = HealthSummary.of(listOf(session(reconnects = 3)))
        assertThat(dropped.score()).isLessThan(clean.score())
    }

    @Test
    fun `streams that never start are penalised and count as evidence`() {
        val summary = HealthSummary.of(listOf(session(watchedMinutes = 0, startupMillis = -1), session(watchedMinutes = 0, startupMillis = -1)))
        assertThat(summary.failedStarts).isEqualTo(2)
        assertThat(summary.avgStartupMillis).isEqualTo(-1)
        assertThat(summary.confident).isTrue()
        assertThat(summary.score()).isAtMost(55)
    }

    @Test
    fun `mbps formats small and large rates`() {
        assertThat(DiagnosticsVerdict.mbps(0)).isEqualTo("–")
        assertThat(DiagnosticsVerdict.mbps(4_500_000)).isEqualTo("4.5 Mbps")
        assertThat(DiagnosticsVerdict.mbps(86_000_000)).isEqualTo("86 Mbps")
    }
}
