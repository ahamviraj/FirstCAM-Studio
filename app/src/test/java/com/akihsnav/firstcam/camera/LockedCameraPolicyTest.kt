package com.akihsnav.firstcam.camera

import android.hardware.camera2.CameraMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockedCameraPolicyTest {
    @Test
    fun chooseTargetFpsRangePrefersFixed30() {
        val ranges = listOf(
            IntRangeValue(15, 30),
            IntRangeValue(30, 30),
            IntRangeValue(24, 60)
        )
        assertEquals(IntRangeValue(30, 30), LockedCameraPolicy.chooseTargetFpsRange(ranges))
    }

    @Test
    fun chooseTargetFpsRangeFallsBackToRangeContaining30() {
        val ranges = listOf(IntRangeValue(15, 30), IntRangeValue(24, 24))
        assertEquals(IntRangeValue(15, 30), LockedCameraPolicy.chooseTargetFpsRange(ranges))
    }

    @Test
    fun chooseAntibandingPrefers50HzThenAuto() {
        assertEquals(
            CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_50HZ,
            LockedCameraPolicy.chooseAntibandingMode(listOf("60HZ", "50HZ", "AUTO"))
        )
        assertEquals(
            CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_AUTO,
            LockedCameraPolicy.chooseAntibandingMode(listOf("60HZ", "AUTO"))
        )
        assertNull(LockedCameraPolicy.chooseAntibandingMode(listOf("OFF")))
    }

    @Test
    fun buildLockPlanFallsBackWhenAwbLockUnsupported() {
        val legacyCap = CameraCapability(
            cameraId = "0",
            lensFacing = "BACK",
            hardwareLevel = "LEGACY",
            manualSensorSupported = false,
            isoRange = null,
            exposureTimeRangeNs = null,
            aeLockAvailable = true,
            awbLockAvailable = false,
            supportedFpsRanges = emptyList(),
            supportedVideoResolutions = emptyList(),
            antibandingModes = emptyList(),
            stabilizationModes = emptyList(),
            lowLightBoostSupported = false
        )

        val plan = LockedCameraPolicy.buildLockPlan(legacyCap)
        assertFalse(plan.lockAwb)
        assertTrue(plan.lockAe)
        assertEquals("AWB lock unsupported", plan.fallbackReason)
    }
}
