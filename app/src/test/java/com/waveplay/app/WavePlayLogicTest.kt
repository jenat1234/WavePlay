package com.waveplay.app

import com.waveplay.app.util.formatCountdownSeconds
import com.waveplay.app.util.formatDurationMs
import org.junit.Assert.assertEquals
import org.junit.Test

class WavePlayLogicTest {

    @Test
    fun formatDurationMs_formatsMinutesAndHours() {
        assertEquals("00:00", formatDurationMs(0L))
        assertEquals("03:45", formatDurationMs(225_000L))
        assertEquals("1:02:05", formatDurationMs(3_725_000L))
    }

    @Test
    fun formatCountdownSeconds_formatsCorrectly() {
        assertEquals("00:59", formatCountdownSeconds(59L))
        assertEquals("15:00", formatCountdownSeconds(900L))
        assertEquals("1:00:00", formatCountdownSeconds(3600L))
    }
}
