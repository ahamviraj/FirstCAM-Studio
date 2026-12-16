package com.akihsnav.firstcam.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akihsnav.firstcam.camera.CameraCapability
import com.akihsnav.firstcam.camera.CapabilityScanner
import com.akihsnav.firstcam.camera.DeviceCapabilityReport
import com.akihsnav.firstcam.ui.theme.FirstCamColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CapabilityDebugScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<DeviceCapabilityReport?>(null) }
    var savedFile by remember { mutableStateOf<File?>(null) }
    var statusMessage by remember { mutableStateOf("Scanning cameras...") }

    fun rescan() {
        scope.launch {
            statusMessage = "Scanning cameras..."
            runCatching { CapabilityScanner.scanAndSave(context) }
                .onSuccess { (r, f) ->
                    report = r
                    savedFile = f
                    statusMessage = "Saved JSON to ${f.absolutePath}"
                }
                .onFailure { err ->
                    statusMessage = "Scan failed: ${err.message ?: err.javaClass.simpleName}"
                }
        }
    }

    LaunchedEffect(Unit) {
        rescan()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Camera Capability Report",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = statusMessage,
            style = MaterialTheme.typography.labelMedium,
            color = FirstCamColors.Mist
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { rescan() }) {
                Text("Rescan & Save")
            }
            OutlinedButton(
                enabled = report != null,
                onClick = {
                    report?.let {
                        copyText(context, it.toJson())
                        statusMessage = "Copied JSON to clipboard (${savedFile?.name ?: "report"})"
                    }
                }
            ) {
                Text("Copy JSON")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        val currentReport = report
        if (currentReport != null) {
            Text(
                text = "${currentReport.deviceManufacturer} ${currentReport.deviceModel} (API ${currentReport.sdkInt})",
                style = MaterialTheme.typography.bodyMedium,
                color = FirstCamColors.Light
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(currentReport.cameras, key = { it.cameraId }) { cam ->
                    CameraCapabilityCard(cam)
                }
            }
        }
    }
}

@Composable
private fun CameraCapabilityCard(cam: CameraCapability) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FirstCamColors.Graphite),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Camera ${cam.cameraId} · ${cam.lensFacing} (${cam.hardwareLevel})",
                style = MaterialTheme.typography.bodyMedium,
                color = FirstCamColors.Light
            )
            CapabilityRow("MANUAL_SENSOR", cam.manualSensorSupported.toString())
            CapabilityRow("AE Lock / AWB Lock", "${cam.aeLockAvailable} / ${cam.awbLockAvailable}")
            CapabilityRow("Low Light Boost", cam.lowLightBoostSupported.toString())
            CapabilityRow(
                "ISO Range",
                cam.isoRange?.let { "${it.min} - ${it.max}" } ?: "N/A"
            )
            CapabilityRow(
                "Exposure (ns)",
                cam.exposureTimeRangeNs?.let { "${it.minNs} - ${it.maxNs}" } ?: "N/A"
            )
            CapabilityRow(
                "FPS Ranges",
                cam.supportedFpsRanges.joinToString(", ") { "${it.min}..${it.max}" }.ifEmpty { "N/A" }
            )
            CapabilityRow(
                "Antibanding",
                cam.antibandingModes.joinToString(", ").ifEmpty { "N/A" }
            )
            CapabilityRow(
                "Stabilization",
                cam.stabilizationModes.joinToString(", ").ifEmpty { "N/A" }
            )
            CapabilityRow(
                "Video Sizes (top 6)",
                cam.supportedVideoResolutions.take(6).joinToString(", ") { "${it.width}x${it.height}" }
                    .ifEmpty { "N/A" }
            )
        }
    }
}

@Composable
private fun CapabilityRow(label: String, value: String) {
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.labelMedium,
        color = FirstCamColors.Paper
    )
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("FirstCAM Capability Report", text))
}
