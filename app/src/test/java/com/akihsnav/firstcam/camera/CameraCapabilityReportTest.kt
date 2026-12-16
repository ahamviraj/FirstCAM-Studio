package com.akihsnav.firstcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraCapabilityReportTest {
    @Test
    fun toJsonIncludesAllRequiredFields() {
        val report = DeviceCapabilityReport(
            deviceManufacturer = "Google",
            deviceModel = "Pixel \"Test\"",
            sdkInt = 34,
            cameras = listOf(
                CameraCapability(
                    cameraId = "0",
                    lensFacing = "BACK",
                    hardwareLevel = "FULL",
                    manualSensorSupported = true,
                    isoRange = IntRangeValue(50, 3200),
                    exposureTimeRangeNs = LongRangeValue(100_000L, 1_000_000_000L),
                    aeLockAvailable = true,
                    awbLockAvailable = true,
                    supportedFpsRanges = listOf(IntRangeValue(30, 30), IntRangeValue(15, 30)),
                    supportedVideoResolutions = listOf(SizeValue(1920, 1080)),
                    antibandingModes = listOf("50HZ", "60HZ", "AUTO"),
                    stabilizationModes = listOf("OFF", "ON"),
                    lowLightBoostSupported = false
                )
            )
        )

        val json = report.toJson()
        assertTrue(json.contains("\"deviceModel\": \"Pixel \\\"Test\\\"\""))
        assertTrue(json.contains("\"manualSensorSupported\": true"))
        assertTrue(json.contains("\"isoRange\": {\"min\": 50, \"max\": 3200}"))
        assertTrue(json.contains("\"exposureTimeRangeNs\": {\"minNs\": 100000, \"maxNs\": 1000000000}"))
        assertTrue(json.contains("\"aeLockAvailable\": true"))
        assertTrue(json.contains("\"awbLockAvailable\": true"))
        assertTrue(json.contains("\"antibandingModes\": [\"50HZ\", \"60HZ\", \"AUTO\"]"))
        assertTrue(json.contains("\"stabilizationModes\": [\"OFF\", \"ON\"]"))
        assertTrue(json.contains("\"lowLightBoostSupported\": false"))
    }

    @Test
    fun nullRangesSerializeAsJsonNull() {
        val cam = CameraCapability(
            cameraId = "1",
            lensFacing = "FRONT",
            hardwareLevel = "LIMITED",
            manualSensorSupported = false,
            isoRange = null,
            exposureTimeRangeNs = null,
            aeLockAvailable = false,
            awbLockAvailable = false,
            supportedFpsRanges = emptyList(),
            supportedVideoResolutions = emptyList(),
            antibandingModes = emptyList(),
            stabilizationModes = emptyList(),
            lowLightBoostSupported = false
        )

        val json = cam.toJson("")
        assertTrue(json.contains("\"isoRange\": null"))
        assertTrue(json.contains("\"exposureTimeRangeNs\": null"))
        assertEquals("FRONT", cam.lensFacing)
    }
}
