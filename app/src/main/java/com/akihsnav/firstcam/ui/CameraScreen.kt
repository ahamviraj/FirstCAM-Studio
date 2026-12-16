package com.akihsnav.firstcam.ui

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.akihsnav.firstcam.camera.CapabilityScanner
import com.akihsnav.firstcam.camera.DeviceCapabilityReport
import com.akihsnav.firstcam.camera.LockedCameraController
import com.akihsnav.firstcam.camera.RecordingState
import com.akihsnav.firstcam.metering.DeviceHealthMonitor
import com.akihsnav.firstcam.metering.LumaFrameAnalyzer
import com.akihsnav.firstcam.metering.MeteringSnapshot
import com.akihsnav.firstcam.ui.theme.FirstCamColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(
    onOpenCapabilities: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val controller = remember { LockedCameraController(context) }
    val lockStatus by controller.lockStatus.collectAsState()
    val recordingState by controller.recordingState.collectAsState()

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var report by remember { mutableStateOf<DeviceCapabilityReport?>(null) }
    var metering by remember { mutableStateOf(MeteringSnapshot()) }
    var health by remember { mutableStateOf(DeviceHealthMonitor.read(context)) }
    var showFramingGuide by remember { mutableStateOf(true) }
    val previewView = remember { PreviewView(context) }

    val imageAnalysis = remember {
        ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .apply {
                setAnalyzer(
                    ContextCompat.getMainExecutor(context),
                    LumaFrameAnalyzer { snapshot -> metering = snapshot }
                )
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            imageAnalysis.clearAnalyzer()
            controller.release()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            health = DeviceHealthMonitor.read(context)
            delay(5_000L)
        }
    }

    LaunchedEffect(lensFacing) {
        if (report == null) {
            report = runCatching { CapabilityScanner.scanAndSave(context).first }.getOrNull()
        }
        controller.bind(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            lensFacing = lensFacing,
            report = report,
            extraUseCases = listOf(imageAnalysis)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        CameraOverlay(
            metering = metering,
            health = health,
            showFramingGuide = showFramingGuide,
            modifier = Modifier.fillMaxSize()
        )

        // Top status bar
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(12.dp)
                .background(FirstCamColors.Ink.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (lensFacing == CameraSelector.LENS_FACING_BACK) "REAR · 1080p30" else "FRONT · 1080p30",
                    style = MaterialTheme.typography.labelMedium,
                    color = FirstCamColors.Light
                )
                OutlinedButton(onClick = onOpenCapabilities) {
                    Text("Capabilities")
                }
            }
            Text(
                text = "AWB:${if (lockStatus.awbLocked) "LOCK" else "AUTO"}  " +
                    "AE:${if (lockStatus.aeLocked) "LOCK" else "AUTO"}  " +
                    "AF:${if (lockStatus.afLocked) "LOCK" else "AUTO"}",
                style = MaterialTheme.typography.labelMedium,
                color = FirstCamColors.Paper
            )
            lockStatus.note?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    color = FirstCamColors.Light
                )
            }
            when (val state = recordingState) {
                is RecordingState.Settling -> Text(
                    text = "Settling AE/AWB...",
                    style = MaterialTheme.typography.labelMedium,
                    color = FirstCamColors.Light
                )
                is RecordingState.Recording -> Text(
                    text = "REC ${state.elapsedSeconds}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = FirstCamColors.Rec
                )
                is RecordingState.Saved -> Text(
                    text = "Saved: ${state.uriString}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FirstCamColors.Good
                )
                is RecordingState.Error -> Text(
                    text = state.message,
                    style = MaterialTheme.typography.labelMedium,
                    color = FirstCamColors.Rec
                )
                RecordingState.Idle -> Unit
            }
        }

        // Bottom controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .background(FirstCamColors.Ink.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isRecording = recordingState is RecordingState.Recording

            OutlinedButton(
                enabled = !isRecording,
                onClick = {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                        CameraSelector.LENS_FACING_FRONT
                    } else {
                        CameraSelector.LENS_FACING_BACK
                    }
                }
            ) {
                Text("Flip")
            }

            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) FirstCamColors.Rec else FirstCamColors.Light,
                    contentColor = FirstCamColors.Ink
                ),
                onClick = {
                    if (isRecording) {
                        controller.stopRecording()
                    } else {
                        scope.launch {
                            controller.settleAndLock()
                            controller.startRecording(lifecycleOwner)
                        }
                    }
                }
            ) {
                Text(if (isRecording) "Stop" else "Lock & Record")
            }

            OutlinedButton(
                enabled = !isRecording,
                onClick = {
                    scope.launch { controller.unlockSettings() }
                }
            ) {
                Text("Unlock")
            }

            OutlinedButton(
                enabled = !isRecording,
                onClick = { showFramingGuide = !showFramingGuide }
            ) {
                Text(if (showFramingGuide) "Grid" else "No Grid")
            }
        }

        Spacer(modifier = Modifier.height(1.dp))
    }
}
