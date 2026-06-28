package com.jdx.videoplayer.util

import org.junit.Assert.assertEquals
import org.junit.Test

class UiFormatTimeTest {

    @Test fun zero_returns_00_00()         = assertEquals("00:00", Ui.formatTime(0L))
    @Test fun negative_returns_00_00()     = assertEquals("00:00", Ui.formatTime(-5L))
    @Test fun seconds_only()               = assertEquals("00:05", Ui.formatTime(5L))
    @Test fun seconds_two_digit()          = assertEquals("00:45", Ui.formatTime(45L))
    @Test fun minute_seconds()             = assertEquals("05:30", Ui.formatTime(330L))
    @Test fun hour_minute_seconds()        = assertEquals("1:23:45", Ui.formatTime(5025L))
    @Test fun large_value()                = assertEquals("100:00:00", Ui.formatTime(360_000L))
    @Test fun exactly_one_hour()           = assertEquals("1:00:00", Ui.formatTime(3600L))
}
