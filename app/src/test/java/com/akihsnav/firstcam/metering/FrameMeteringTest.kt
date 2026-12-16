package com.akihsnav.firstcam.metering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameMeteringTest {
    @Test
    fun darkFrameClassifiedAsUnder() {
        val bytes = ByteArray(100 * 100) { 20.toByte() }
        val snapshot = FrameMetering.analyzeLuma(bytes, width = 100, height = 100, rowStride = 100, step = 1)
        assertEquals(ExposureZone.UNDER, snapshot.exposureZone)
        assertTrue(snapshot.centerLuma < 0.25f)
        assertEquals(1.0f, snapshot.histogram[1], 0.01f)
    }

    @Test
    fun midFrameClassifiedAsGood() {
        val bytes = ByteArray(100 * 100) { 128.toByte() }
        val snapshot = FrameMetering.analyzeLuma(bytes, width = 100, height = 100, rowStride = 100, step = 1)
        assertEquals(ExposureZone.GOOD, snapshot.exposureZone)
        assertEquals(128f / 255f, snapshot.centerLuma, 0.01f)
    }

    @Test
    fun brightFrameClassifiedAsOver() {
        val bytes = ByteArray(100 * 100) { 240.toByte() }
        val snapshot = FrameMetering.analyzeLuma(bytes, width = 100, height = 100, rowStride = 100, step = 1)
        assertEquals(ExposureZone.OVER, snapshot.exposureZone)
        assertTrue(snapshot.centerLuma > 0.78f)
    }
}
