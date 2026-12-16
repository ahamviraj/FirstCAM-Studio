package com.akihsnav.firstcam.camera

/**
 * Serializable capability snapshot for all cameras on the device.
 */
data class DeviceCapabilityReport(
    val deviceManufacturer: String,
    val deviceModel: String,
    val sdkInt: Int,
    val cameras: List<CameraCapability>
) {
    fun toJson(): String = buildString {
        append("{\n")
        append("  \"deviceManufacturer\": ").append(jsonString(deviceManufacturer)).append(",\n")
        append("  \"deviceModel\": ").append(jsonString(deviceModel)).append(",\n")
        append("  \"sdkInt\": ").append(sdkInt).append(",\n")
        append("  \"cameras\": [")
        if (cameras.isNotEmpty()) {
            append("\n")
            cameras.forEachIndexed { index, cam ->
                append(cam.toJson(indent = "    "))
                if (index < cameras.lastIndex) append(",")
                append("\n")
            }
            append("  ")
        }
        append("]\n")
        append("}")
    }
}

data class CameraCapability(
    val cameraId: String,
    val lensFacing: String,
    val hardwareLevel: String,
    val manualSensorSupported: Boolean,
    val isoRange: IntRangeValue?,
    val exposureTimeRangeNs: LongRangeValue?,
    val aeLockAvailable: Boolean,
    val awbLockAvailable: Boolean,
    val supportedFpsRanges: List<IntRangeValue>,
    val supportedVideoResolutions: List<SizeValue>,
    val antibandingModes: List<String>,
    val stabilizationModes: List<String>,
    val lowLightBoostSupported: Boolean
) {
    internal fun toJson(indent: String): String = buildString {
        val inner = "$indent  "
        append(indent).append("{\n")
        append(inner).append("\"cameraId\": ").append(jsonString(cameraId)).append(",\n")
        append(inner).append("\"lensFacing\": ").append(jsonString(lensFacing)).append(",\n")
        append(inner).append("\"hardwareLevel\": ").append(jsonString(hardwareLevel)).append(",\n")
        append(inner).append("\"manualSensorSupported\": ").append(manualSensorSupported).append(",\n")
        append(inner).append("\"isoRange\": ").append(isoRange?.toJson() ?: "null").append(",\n")
        append(inner).append("\"exposureTimeRangeNs\": ").append(exposureTimeRangeNs?.toJson() ?: "null").append(",\n")
        append(inner).append("\"aeLockAvailable\": ").append(aeLockAvailable).append(",\n")
        append(inner).append("\"awbLockAvailable\": ").append(awbLockAvailable).append(",\n")
        append(inner).append("\"supportedFpsRanges\": [")
        append(supportedFpsRanges.joinToString(", ") { it.toJson() })
        append("],\n")
        append(inner).append("\"supportedVideoResolutions\": [")
        append(supportedVideoResolutions.joinToString(", ") { it.toJson() })
        append("],\n")
        append(inner).append("\"antibandingModes\": [")
        append(antibandingModes.joinToString(", ") { jsonString(it) })
        append("],\n")
        append(inner).append("\"stabilizationModes\": [")
        append(stabilizationModes.joinToString(", ") { jsonString(it) })
        append("],\n")
        append(inner).append("\"lowLightBoostSupported\": ").append(lowLightBoostSupported).append("\n")
        append(indent).append("}")
    }
}

data class IntRangeValue(val min: Int, val max: Int) {
    fun toJson(): String = """{"min": $min, "max": $max}"""
}

data class LongRangeValue(val minNs: Long, val maxNs: Long) {
    fun toJson(): String = """{"minNs": $minNs, "maxNs": $maxNs}"""
}

data class SizeValue(val width: Int, val height: Int) {
    fun toJson(): String = """{"width": $width, "height": $height}"""
}

internal fun jsonString(value: String): String = buildString {
    append('"')
    for (ch in value) {
        when (ch) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch.code < 0x20) {
                append("\\u%04x".format(ch.code))
            } else {
                append(ch)
            }
        }
    }
    append('"')
}
