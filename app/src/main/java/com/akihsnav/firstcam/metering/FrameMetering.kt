package com.akihsnav.firstcam.metering

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

enum class ExposureZone {
    UNDER,
    GOOD,
    OVER
}

data class MeteringSnapshot(
    val histogram: List<Float> = List(HISTOGRAM_BINS) { 0f },
    val centerLuma: Float = 0f,
    val exposureZone: ExposureZone = ExposureZone.UNDER
) {
    companion object {
        const val HISTOGRAM_BINS = 16
    }
}

/**
 * Computes a 16-bin luma histogram and central face-region exposure from Y-plane bytes.
 */
object FrameMetering {

    private const val BINS = MeteringSnapshot.HISTOGRAM_BINS

    fun analyzeLuma(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int,
        step: Int = 4
    ): MeteringSnapshot {
        if (width <= 0 || height <= 0 || yBytes.isEmpty()) return MeteringSnapshot()

        val counts = IntArray(BINS)
        var totalSamples = 0
        var centerSum = 0L
        var centerCount = 0

        val xMin = (width * 0.30f).toInt()
        val xMax = (width * 0.70f).toInt()
        val yMin = (height * 0.20f).toInt()
        val yMax = (height * 0.65f).toInt()

        var y = 0
        while (y < height) {
            val rowOffset = y * rowStride
            var x = 0
            while (x < width) {
                val idx = rowOffset + x
                if (idx < yBytes.size) {
                    val luma = yBytes[idx].toInt() and 0xFF
                    val bin = (luma * BINS / 256).coerceIn(0, BINS - 1)
                    counts[bin]++
                    totalSamples++
                    if (x in xMin..xMax && y in yMin..yMax) {
                        centerSum += luma
                        centerCount++
                    }
                }
                x += step
            }
            y += step
        }

        if (totalSamples == 0) return MeteringSnapshot()

        val maxCount = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
        val normalizedHist = counts.map { it.toFloat() / maxCount.toFloat() }
        val centerLuma = if (centerCount > 0) {
            (centerSum.toFloat() / centerCount.toFloat()) / 255f
        } else {
            0f
        }

        return MeteringSnapshot(
            histogram = normalizedHist,
            centerLuma = centerLuma,
            exposureZone = classifyExposure(centerLuma)
        )
    }

    fun classifyExposure(luma: Float): ExposureZone = when {
        luma < 0.25f -> ExposureZone.UNDER
        luma > 0.78f -> ExposureZone.OVER
        else -> ExposureZone.GOOD
    }
}

/**
 * Throttled CameraX ImageAnalysis.Analyzer emitting [MeteringSnapshot] at ~5 Hz.
 */
class LumaFrameAnalyzer(
    private val minIntervalMs: Long = 200L,
    private val onSnapshot: (MeteringSnapshot) -> Unit
) : ImageAnalysis.Analyzer {

    private var lastAnalyzedMs = 0L
    private var reusableBuffer = ByteArray(0)

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastAnalyzedMs < minIntervalMs) return
            lastAnalyzedMs = now

            val yPlane = image.planes.firstOrNull() ?: return
            val buffer = yPlane.buffer
            val size = buffer.remaining()
            if (reusableBuffer.size < size) {
                reusableBuffer = ByteArray(size)
            }
            buffer.get(reusableBuffer, 0, size)

            val snapshot = FrameMetering.analyzeLuma(
                yBytes = reusableBuffer,
                width = image.width,
                height = image.height,
                rowStride = yPlane.rowStride
            )
            onSnapshot(snapshot)
        } finally {
            image.close()
        }
    }
}
