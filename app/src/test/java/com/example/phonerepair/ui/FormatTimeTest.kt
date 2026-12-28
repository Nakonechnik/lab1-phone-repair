package com.example.phonerepair.ui

import com.example.phonerepair.data.sqlSearchPattern
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class FormatTimeTest {
    private val zone = ZoneOffset.UTC
    private val now = 1_800_000_000_000L

    @Test
    fun relativeTimeUsesShortLabels() {
        assertEquals("только что", formatRelativeTime(now - 20_000, now, zone))
        assertEquals("3 мин назад", formatRelativeTime(now - 3 * 60_000, now, zone))
        assertEquals("вчера", formatRelativeTime(now - 26 * 3_600_000, now, zone))
    }

    @Test
    fun searchEscapesLikeWildcards() {
        assertEquals("", sqlSearchPattern("  "))
        assertEquals("%SC-2401%", sqlSearchPattern("SC-2401"))
        assertEquals("%100\\%%", sqlSearchPattern("100%"))
    }
}
