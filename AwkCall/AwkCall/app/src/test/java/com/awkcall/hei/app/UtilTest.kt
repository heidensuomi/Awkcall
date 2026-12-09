package com.awkcall.hei.app

import com.awkcall.hei.app.util.formatDuration
import com.awkcall.hei.app.util.secondsLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class UtilTest {
    @Test
    fun secondsLabel_pluralises() {
        assertEquals("1 second", secondsLabel(1))
        assertEquals("10 seconds", secondsLabel(10))
        assertEquals("30 seconds", secondsLabel(30))
    }

    @Test
    fun formatDuration_minutesAndHours() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("00:59", formatDuration(59))
        assertEquals("01:05", formatDuration(65))
        assertEquals("1:01:01", formatDuration(3661))
        assertEquals("00:00", formatDuration(-5))
    }
}
