package com.etrisad.zenith.data.local.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LogBufferTest {

    @Before
    fun setUp() {
        DbLogBuffer.clear()
        OverlayLogBuffer.clear()
        UsageGraphLogBuffer.clear()
    }

    @Test
    fun dbLogBufferEnforcesRingCapacityAndTrim() {
        repeat(1_200) { i ->
            DbLogBuffer.d("Tag", "msg-$i")
        }
        val all = DbLogBuffer.getAll()
        assertEquals(1_000, all.size)
        assertEquals("msg-200", all.first().message)
        assertEquals("msg-1199", all.last().message)

        DbLogBuffer.trimTo(100)
        val trimmed = DbLogBuffer.getAll()
        assertEquals(100, trimmed.size)
        assertEquals("msg-1100", trimmed.first().message)
        assertEquals("msg-1199", trimmed.last().message)
    }

    @Test
    fun overlayAndUsageBuffersFilterAndTrimCorrectly() {
        repeat(600) { i ->
            if (i % 2 == 0) OverlayLogBuffer.d("A", "ov-$i")
            else OverlayLogBuffer.e("B", "ov-$i")
            UsageGraphLogBuffer.w("UG", "ug-$i")
        }
        assertEquals(350, OverlayLogBuffer.getAll().size)
        assertTrue(OverlayLogBuffer.getFiltered(tag = "B", level = OverlayLogEntry.Level.E).isNotEmpty())
        OverlayLogBuffer.trimTo(50)
        assertEquals(50, OverlayLogBuffer.getAll().size)

        assertEquals(500, UsageGraphLogBuffer.getAll().size)
        UsageGraphLogBuffer.trimTo(25)
        assertEquals(25, UsageGraphLogBuffer.getAll().size)
    }
}
