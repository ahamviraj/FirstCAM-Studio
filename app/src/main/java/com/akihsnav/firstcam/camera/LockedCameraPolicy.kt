package com.akihsnav.firstcam.camera

import android.hardware.camera2.CameraMetadata

/**
 * Pure capability-gating and fallback rules for Path 1 (locked auto settings).
 */
object LockedCameraPolicy {

    fun chooseTargetFpsRange(supportedRanges: List<IntRangeValue>): IntRangeValue? {
        if (supportedRanges.isEmpty()) return null
        return supportedRanges.firstOrNull { it.min == 30 && it.max == 30 }
            ?: supportedRanges.firstOrNull { 30 in it.min..it.max && it.max == 30 }
            ?: supportedRanges.firstOrNull { 30 in it.min..it.max }
    }

    fun chooseAntibandingMode(supportedModes: List<String>): Int? = when {
        supportedModes.contains("50HZ") -> CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_50HZ
        supportedModes.contains("AUTO") -> CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_AUTO
        supportedModes.contains("60HZ") -> CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_60HZ
        else -> null
    }

    fun buildLockPlan(capability: CameraCapability?): LockPlan {
        if (capability == null) {
            return LockPlan(
                lockAwb = false,
                lockAe = false,
                fallbackReason = "Capability report unavailable; using CameraX auto-lock only"
            )
        }
        val notes = buildList {
            if (!capability.awbLockAvailable) add("AWB lock unsupported")
            if (!capability.aeLockAvailable) add("AE lock unsupported")
        }
        return LockPlan(
            lockAwb = capability.awbLockAvailable,
            lockAe = capability.aeLockAvailable,
            fallbackReason = notes.joinToString("; ").ifEmpty { null }
        )
    }
}

data class LockPlan(
    val lockAwb: Boolean,
    val lockAe: Boolean,
    val fallbackReason: String?
)

data class LockStatus(
    val awbLocked: Boolean = false,
    val aeLocked: Boolean = false,
    val afLocked: Boolean = false,
    val note: String? = null
)

sealed interface RecordingState {
    data object Idle : RecordingState
    data object Settling : RecordingState
    data class Recording(val elapsedSeconds: Long) : RecordingState
    data class Saved(val uriString: String) : RecordingState
    data class Error(val message: String) : RecordingState
}
