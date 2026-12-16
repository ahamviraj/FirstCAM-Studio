package com.akihsnav.firstcam.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.akihsnav.firstcam.metering.DeviceHealth
import com.akihsnav.firstcam.metering.ExposureZone
import com.akihsnav.firstcam.metering.MeteringSnapshot
import com.akihsnav.firstcam.metering.ThermalState
import com.akihsnav.firstcam.ui.theme.FirstCamColors
import java.util.Locale

@Composable
fun CameraOverlay(
    metering: MeteringSnapshot,
    health: DeviceHealth,
    showFramingGuide: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (showFramingGuide) {
            FramingGuideCanvas(modifier = Modifier.fillMaxSize())
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .background(FirstCamColors.Ink.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FaceExposureBar(metering = metering)
                DeviceHealthRow(health = health)
            }

            HistogramCard(
                histogram = metering.histogram,
                modifier = Modifier
                    .background(FirstCamColors.Ink.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun FramingGuideCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val gridColor = FirstCamColors.Paper.copy(alpha = 0.28f)
        val eyeLineColor = FirstCamColors.Light.copy(alpha = 0.45f)
        val stroke = 1.5f

        val thirdW = size.width / 3f
        val thirdH = size.height / 3f

        // Rule-of-thirds grid
        drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), stroke)
        drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), stroke)
        drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), stroke)
        drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), stroke)

        // Upper-third eye-line target tick
        val centerX = size.width / 2f
        val tickHalf = 28f
        drawLine(
            color = eyeLineColor,
            start = Offset(centerX - tickHalf, thirdH),
            end = Offset(centerX + tickHalf, thirdH),
            strokeWidth = 3f
        )
    }
}

@Composable
private fun FaceExposureBar(metering: MeteringSnapshot) {
    val zoneColor = when (metering.exposureZone) {
        ExposureZone.GOOD -> FirstCamColors.Good
        ExposureZone.UNDER -> FirstCamColors.Light
        ExposureZone.OVER -> FirstCamColors.Rec
    }
    val label = when (metering.exposureZone) {
        ExposureZone.GOOD -> "FACE OK"
        ExposureZone.UNDER -> "FACE DARK"
        ExposureZone.OVER -> "FACE CLIP"
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = "$label · ${(metering.centerLuma * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = zoneColor
        )
        Canvas(
            modifier = Modifier
                .width(132.dp)
                .height(8.dp)
        ) {
            drawRect(
                color = FirstCamColors.Graphite,
                size = size
            )
            // Target good zone (25%..78%)
            drawRect(
                color = FirstCamColors.Good.copy(alpha = 0.25f),
                topLeft = Offset(size.width * 0.25f, 0f),
                size = Size(size.width * 0.53f, size.height)
            )
            val markerX = (metering.centerLuma.coerceIn(0f, 1f)) * size.width
            drawRect(
                color = zoneColor,
                topLeft = Offset((markerX - 3f).coerceAtLeast(0f), 0f),
                size = Size(6f, size.height)
            )
        }
    }
}

@Composable
private fun HistogramCard(
    histogram: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .width(96.dp)
            .height(44.dp)
    ) {
        val count = histogram.size.coerceAtLeast(1)
        val barWidth = size.width / count
        histogram.forEachIndexed { index, value ->
            val h = value.coerceIn(0f, 1f) * size.height
            drawRect(
                color = FirstCamColors.Paper.copy(alpha = 0.85f),
                topLeft = Offset(index * barWidth, size.height - h),
                size = Size((barWidth - 1f).coerceAtLeast(1f), h)
            )
        }
    }
}

@Composable
private fun DeviceHealthRow(health: DeviceHealth) {
    val batText = if (health.batteryPercent >= 0) "${health.batteryPercent}%" else "--"
    val storageText = String.format(Locale.US, "%.1f GB", health.freeStorageGb)
    val heatText = when (health.thermalState) {
        ThermalState.OK -> "TEMP OK"
        ThermalState.WARM -> "WARM"
        ThermalState.HOT -> "HEAT WARN"
    }
    val heatColor = when (health.thermalState) {
        ThermalState.OK -> FirstCamColors.Mist
        ThermalState.WARM -> FirstCamColors.Light
        ThermalState.HOT -> FirstCamColors.Rec
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "BAT $batText · $storageText",
            style = MaterialTheme.typography.labelMedium,
            color = FirstCamColors.Mist
        )
        Text(
            text = heatText,
            style = MaterialTheme.typography.labelMedium,
            color = heatColor
        )
    }
}
