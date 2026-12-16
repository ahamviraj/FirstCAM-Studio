package com.akihsnav.firstcam.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaRecorder
import android.os.Build
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Inspects every camera via Camera2 characteristics and CameraX CameraInfo,
 * and persists the resulting capability report as JSON.
 */
object CapabilityScanner {

    const val REPORT_FILENAME = "capability_report.json"

    suspend fun scanAndSave(context: Context): Pair<DeviceCapabilityReport, File> {
        val lowLightMap = queryLowLightBoostSupport(context)
        val report = withContext(Dispatchers.IO) {
            scanCameras(context, lowLightMap)
        }
        val file = withContext(Dispatchers.IO) {
            File(context.filesDir, REPORT_FILENAME).apply {
                writeText(report.toJson())
            }
        }
        return report to file
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private suspend fun queryLowLightBoostSupport(context: Context): Map<String, Boolean> {
        val provider = getCameraProviderOrNull(context) ?: return emptyMap()
        return buildMap {
            for (info in provider.availableCameraInfos) {
                val cameraId = runCatching { Camera2CameraInfo.from(info).cameraId }.getOrNull()
                    ?: continue
                val supported = runCatching { info.isLowLightBoostSupported }.getOrDefault(false)
                put(cameraId, supported)
            }
        }
    }

    private suspend fun getCameraProviderOrNull(context: Context): ProcessCameraProvider? =
        suspendCancellableCoroutine { cont ->
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                {
                    val provider = runCatching { future.get() }.getOrNull()
                    if (cont.isActive) cont.resume(provider)
                },
                ContextCompat.getMainExecutor(context)
            )
        }

    private fun scanCameras(
        context: Context,
        lowLightByCameraId: Map<String, Boolean>
    ): DeviceCapabilityReport {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameras = manager.cameraIdList.map { id ->
            val chars = manager.getCameraCharacteristics(id)
            readCameraCapability(
                cameraId = id,
                chars = chars,
                lowLightBoostFromCameraX = lowLightByCameraId[id]
            )
        }
        return DeviceCapabilityReport(
            deviceManufacturer = Build.MANUFACTURER,
            deviceModel = Build.MODEL,
            sdkInt = Build.VERSION.SDK_INT,
            cameras = cameras
        )
    }

    private fun readCameraCapability(
        cameraId: String,
        chars: CameraCharacteristics,
        lowLightBoostFromCameraX: Boolean?
    ): CameraCapability {
        val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?: IntArray(0)
        val manualSensor = capabilities.contains(
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        )

        val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)?.let {
            IntRangeValue(it.lower, it.upper)
        }
        val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)?.let {
            LongRangeValue(it.lower, it.upper)
        }

        val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.map { IntRangeValue(it.lower, it.upper) }
            ?: emptyList()

        val streamConfig = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val videoSizes = streamConfig?.getOutputSizes(MediaRecorder::class.java)
            ?.map { SizeValue(it.width, it.height) }
            ?.sortedByDescending { it.width * it.height }
            ?: emptyList()

        val antibanding = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES)
            ?.map { mapAntibandingMode(it) }
            ?: emptyList()

        val stabilization = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            ?.map { mapStabilizationMode(it) }
            ?: emptyList()

        val aeAvailableModes = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES)
            ?: IntArray(0)
        val lowLightFromAeModes = Build.VERSION.SDK_INT >= 35 &&
            aeAvailableModes.contains(CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY)

        return CameraCapability(
            cameraId = cameraId,
            lensFacing = mapLensFacing(chars.get(CameraCharacteristics.LENS_FACING)),
            hardwareLevel = mapHardwareLevel(chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)),
            manualSensorSupported = manualSensor,
            isoRange = isoRange,
            exposureTimeRangeNs = exposureRange,
            aeLockAvailable = chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE) == true,
            awbLockAvailable = chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE) == true,
            supportedFpsRanges = fpsRanges,
            supportedVideoResolutions = videoSizes,
            antibandingModes = antibanding,
            stabilizationModes = stabilization,
            lowLightBoostSupported = lowLightBoostFromCameraX ?: lowLightFromAeModes
        )
    }

    internal fun mapLensFacing(facing: Int?): String = when (facing) {
        CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
        CameraCharacteristics.LENS_FACING_BACK -> "BACK"
        CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNAL"
        else -> "UNKNOWN"
    }

    internal fun mapHardwareLevel(level: Int?): String = when (level) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
        else -> "UNKNOWN"
    }

    internal fun mapAntibandingMode(mode: Int): String = when (mode) {
        CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_OFF -> "OFF"
        CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_50HZ -> "50HZ"
        CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_60HZ -> "60HZ"
        CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_AUTO -> "AUTO"
        else -> "UNKNOWN($mode)"
    }

    internal fun mapStabilizationMode(mode: Int): String = when (mode) {
        CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF -> "OFF"
        CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON -> "ON"
        CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION -> "PREVIEW_STABILIZATION"
        else -> "UNKNOWN($mode)"
    }
}
