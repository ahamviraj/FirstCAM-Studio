package com.akihsnav.firstcam.camera

import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Path 1 camera controller: binds 1080p30 Preview + VideoCapture,
 * settles auto exposure, locks AWB -> AE -> AF, and records under a camera foreground service.
 */
class LockedCameraController(private val context: Context) {

    private val _lockStatus = MutableStateFlow(LockStatus())
    val lockStatus: StateFlow<LockStatus> = _lockStatus.asStateFlow()

    private val _recordingState = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var currentCapability: CameraCapability? = null

    @OptIn(ExperimentalCamera2Interop::class)
    suspend fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        report: DeviceCapabilityReport?,
        extraUseCases: List<UseCase> = emptyList()
    ) {
        val provider = getCameraProvider()
        cameraProvider = provider

        val selector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        val facingName = if (lensFacing == CameraSelector.LENS_FACING_FRONT) "FRONT" else "BACK"
        val cap = report?.cameras?.firstOrNull { it.lensFacing == facingName }
        currentCapability = cap

        val targetFps = cap?.let { LockedCameraPolicy.chooseTargetFpsRange(it.supportedFpsRanges) }
        val antibanding = cap?.let { LockedCameraPolicy.chooseAntibandingMode(it.antibandingModes) }

        val previewBuilder = Preview.Builder()
        applyCamera2Defaults(previewBuilder, targetFps, antibanding)
        val preview = previewBuilder.build().apply {
            surfaceProvider = previewView.surfaceProvider
        }

        val qualitySelector = QualitySelector.from(
            Quality.FHD,
            FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)
        )
        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .build()

        val videoBuilder = VideoCapture.Builder(recorder)
        applyCamera2Defaults(videoBuilder, targetFps, antibanding)
        val video = videoBuilder.build()
        videoCapture = video

        provider.unbindAll()
        val useCases = listOf(preview, video) + extraUseCases
        boundCamera = provider.bindToLifecycle(
            lifecycleOwner,
            selector,
            *useCases.toTypedArray()
        )
        _lockStatus.value = LockStatus()
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun <T> applyCamera2Defaults(
        extenderTarget: androidx.camera.core.ExtendableBuilder<T>,
        targetFps: IntRangeValue?,
        antibanding: Int?
    ) {
        val ext = Camera2Interop.Extender(extenderTarget)
        if (targetFps != null) {
            ext.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                Range(targetFps.min, targetFps.max)
            )
        }
        if (antibanding != null) {
            ext.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,
                antibanding
            )
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    suspend fun settleAndLock(): LockStatus {
        val camera = boundCamera ?: return LockStatus(note = "Camera not bound")
        _recordingState.value = RecordingState.Settling

        // Let AE/AWB settle briefly before locking
        delay(800)

        val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
        val centerPoint = factory.createPoint(0.5f, 0.5f)
        val action = FocusMeteringAction.Builder(
            centerPoint,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
            .disableAutoCancel()
            .build()

        val afLocked = runCatching {
            val future = camera.cameraControl.startFocusAndMetering(action)
            suspendCoroutine { cont ->
                future.addListener(
                    { cont.resume(runCatching { future.get().isFocusSuccessful }.getOrDefault(false)) },
                    ContextCompat.getMainExecutor(context)
                )
            }
        }.getOrDefault(false)

        val plan = LockedCameraPolicy.buildLockPlan(currentCapability)
        val cam2Control = Camera2CameraControl.from(camera.cameraControl)

        // Lock AWB before locking AE per RESEARCH.md R3
        if (plan.lockAwb) {
            cam2Control.setCaptureRequestOptions(
                CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                    .build()
            )
        }
        if (plan.lockAe) {
            cam2Control.setCaptureRequestOptions(
                CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, plan.lockAwb)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                    .build()
            )
        }

        val status = LockStatus(
            awbLocked = plan.lockAwb,
            aeLocked = plan.lockAe,
            afLocked = afLocked,
            note = plan.fallbackReason
        )
        _lockStatus.value = status
        _recordingState.value = RecordingState.Idle
        return status
    }

    @OptIn(ExperimentalCamera2Interop::class)
    suspend fun unlockSettings() {
        val camera = boundCamera ?: return
        camera.cameraControl.cancelFocusAndMetering()
        Camera2CameraControl.from(camera.cameraControl).clearCaptureRequestOptions()
        _lockStatus.value = LockStatus()
    }

    fun startRecording(lifecycleOwner: LifecycleOwner) {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            _recordingState.value = RecordingState.Error("App must be visible to start camera service")
            return
        }
        val capture = videoCapture ?: run {
            _recordingState.value = RecordingState.Error("VideoCapture not ready")
            return
        }

        CameraForegroundService.start(context)

        val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "FirstCAM_$name")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FirstCAM Studio")
            }
        }

        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
            .setContentValues(contentValues)
            .build()

        activeRecording = capture.output
            .prepareRecording(context, outputOptions)
            .start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        _recordingState.value = RecordingState.Recording(0L)
                    }
                    is VideoRecordEvent.Status -> {
                        val secs = TimeUnit.NANOSECONDS.toSeconds(event.recordingStats.recordedDurationNanos)
                        _recordingState.value = RecordingState.Recording(secs)
                    }
                    is VideoRecordEvent.Finalize -> {
                        CameraForegroundService.stop(context)
                        activeRecording = null
                        if (event.hasError()) {
                            _recordingState.value = RecordingState.Error(
                                "Recording error (${event.error}): ${event.cause?.message ?: "unknown"}"
                            )
                        } else {
                            _recordingState.value = RecordingState.Saved(
                                event.outputResults.outputUri.toString()
                            )
                        }
                    }
                }
            }
    }

    fun stopRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    fun release() {
        stopRecording()
        CameraForegroundService.stop(context)
        cameraProvider?.unbindAll()
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun boundCameraId(): String? = boundCamera?.cameraInfo?.let {
        runCatching { Camera2CameraInfo.from(it).cameraId }.getOrNull()
    }

    private suspend fun getCameraProvider(): ProcessCameraProvider =
        suspendCoroutine { cont ->
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                { cont.resume(future.get()) },
                ContextCompat.getMainExecutor(context)
            )
        }
}
