package com.example.hardware

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.core.logging.LauncherErrorLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs

enum class CameraGestureType(val label: String) {
    WAVE_RIGHT("Air Wave Right"),
    WAVE_LEFT("Air Wave Left"),
    HAND_COVER("Proximity Cover")
}

data class CameraGestureTelemetry(
    val active: Boolean = false,
    val meanLuminance: Float = 0f,
    val motionEnergy: Float = 0f,
    val lastGesture: String = "Standby",
    val cameraAvailable: Boolean = true
)

/**
 * Real on-device CameraX front-camera optical luminance & left/right flux gesture analyzer.
 * Zero camera frames are ever stored or transmitted — strictly local Y-plane luminance math.
 */
class CameraGestureEngine(
    private val context: Context,
    private val onGestureDetected: (gesture: CameraGestureType, latencyMs: Long, details: String) -> Unit
) {
    private val analyzerExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null

    private var prevLeftLuma = -1f
    private var prevRightLuma = -1f
    private var prevOverallLuma = -1f
    private var lastTriggerTimeMs = 0L

    private val _telemetry = MutableStateFlow(CameraGestureTelemetry())
    val telemetry: StateFlow<CameraGestureTelemetry> = _telemetry.asStateFlow()

    fun start(lifecycleOwner: LifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    else -> {
                        _telemetry.value = _telemetry.value.copy(
                            active = false,
                            cameraAvailable = false,
                            lastGesture = "No camera hardware available"
                        )
                        return@addListener
                    }
                }

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(analyzerExecutor) { image ->
                    analyzeFrame(image)
                }

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, analysis)
                _telemetry.value = _telemetry.value.copy(
                    active = true,
                    cameraAvailable = true,
                    lastGesture = "Tracking on-device"
                )
                LauncherErrorLogger.record("INFO", "CameraGesture", "CameraX optical gesture pipeline bound")
            } catch (e: Exception) {
                _telemetry.value = _telemetry.value.copy(
                    active = false,
                    lastGesture = "Camera unavailable: ${e.localizedMessage ?: "error"}"
                )
                LauncherErrorLogger.record("WARN", "CameraGesture", "CameraX bind failed", e.message ?: "")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun analyzeFrame(image: ImageProxy) {
        val startNs = System.nanoTime()
        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val width = image.width
            val height = image.height
            val halfW = width / 2

            var leftSum = 0L
            var leftCount = 0
            var rightSum = 0L
            var rightCount = 0

            // Subsample every 8th pixel for ultra-low-power <2ms frame analysis
            val step = 8
            var y = 0
            while (y < height) {
                val rowOffset = y * rowStride
                var x = 0
                while (x < width) {
                    val idx = rowOffset + x
                    if (idx < buffer.limit()) {
                        val luma = buffer.get(idx).toInt() and 0xFF
                        if (x < halfW) {
                            leftSum += luma
                            leftCount++
                        } else {
                            rightSum += luma
                            rightCount++
                        }
                    }
                    x += step
                }
                y += step
            }

            val leftAvg = if (leftCount > 0) leftSum.toFloat() / leftCount else 0f
            val rightAvg = if (rightCount > 0) rightSum.toFloat() / rightCount else 0f
            val overallAvg = (leftAvg + rightAvg) / 2f

            if (prevOverallLuma >= 0f) {
                val deltaLeft = abs(leftAvg - prevLeftLuma)
                val deltaRight = abs(rightAvg - prevRightLuma)
                val motionEnergy = (deltaLeft + deltaRight) / 2f
                val now = System.currentTimeMillis()
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                _telemetry.value = _telemetry.value.copy(
                    active = true,
                    meanLuminance = overallAvg,
                    motionEnergy = motionEnergy
                )

                if (now - lastTriggerTimeMs > 1200L) {
                    when {
                        overallAvg < 22f && prevOverallLuma > 48f -> {
                            lastTriggerTimeMs = now
                            _telemetry.value = _telemetry.value.copy(lastGesture = CameraGestureType.HAND_COVER.label)
                            onGestureDetected(
                                CameraGestureType.HAND_COVER,
                                elapsedMs,
                                "Luminance drop ${prevOverallLuma.toInt()} -> ${overallAvg.toInt()}"
                            )
                        }
                        deltaRight > 28f && deltaRight > deltaLeft * 1.35f -> {
                            lastTriggerTimeMs = now
                            _telemetry.value = _telemetry.value.copy(lastGesture = CameraGestureType.WAVE_RIGHT.label)
                            onGestureDetected(
                                CameraGestureType.WAVE_RIGHT,
                                elapsedMs,
                                "Right flux ${deltaRight.toInt()} vs Left ${deltaLeft.toInt()}"
                            )
                        }
                        deltaLeft > 28f && deltaLeft > deltaRight * 1.35f -> {
                            lastTriggerTimeMs = now
                            _telemetry.value = _telemetry.value.copy(lastGesture = CameraGestureType.WAVE_LEFT.label)
                            onGestureDetected(
                                CameraGestureType.WAVE_LEFT,
                                elapsedMs,
                                "Left flux ${deltaLeft.toInt()} vs Right ${deltaRight.toInt()}"
                            )
                        }
                    }
                }
            }

            prevLeftLuma = leftAvg
            prevRightLuma = rightAvg
            prevOverallLuma = overallAvg
        } finally {
            image.close()
        }
    }

    fun stop() {
        runCatching {
            cameraProvider?.unbindAll()
        }
        prevOverallLuma = -1f
        _telemetry.value = _telemetry.value.copy(active = false, lastGesture = "Standby")
    }

    fun shutdown() {
        stop()
        analyzerExecutor.shutdown()
    }
}
