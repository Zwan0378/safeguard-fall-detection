package com.groupnine.safeguard.sensor

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.sqrt

data class AccelerometerSample(
    val timestampMs: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val activity: String
) {
    val magnitude: Float get() = sqrt(x * x + y * y + z * z)
}

class SensorSimulator(
    private val context: Context,
    private val assetFileName: String = "falls_dataset.csv"
) {
    private var samples: List<AccelerometerSample> = emptyList()
    private var job: Job? = null

    private fun loadDataset() {
        if (samples.isNotEmpty()) return
        val parsed = mutableListOf<AccelerometerSample>()
        try {
            context.assets.open(assetFileName).use { input ->
                BufferedReader(InputStreamReader(input)).use { reader ->
                    var headerSkipped = false
                    reader.forEachLine { line ->
                        if (!headerSkipped) { headerSkipped = true; return@forEachLine }
                        if (line.isBlank()) return@forEachLine
                        val parts = line.split(",")
                        if (parts.size < 5) return@forEachLine
                        try {
                            parsed += AccelerometerSample(
                                timestampMs = parts[0].trim().toLong(),
                                x = parts[1].trim().toFloat(),
                                y = parts[2].trim().toFloat(),
                                z = parts[3].trim().toFloat(),
                                activity = parts[4].trim()
                            )
                        } catch (_: NumberFormatException) {
                        }
                    }
                }
            }
            Log.i(TAG, "Loaded ${parsed.size} samples from $assetFileName")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load $assetFileName: ${e.message}")
        }
        samples = parsed
    }

    fun playOnce(scope: CoroutineScope, onSample: (AccelerometerSample) -> Unit) {
        loadDataset()
        if (samples.isEmpty()) {
            Log.w(TAG, "Dataset is empty — playOnce not started")
            return
        }
        stop()
        job = scope.launch(Dispatchers.Default) {
            Log.i(TAG, "playOnce — replaying ${samples.size} samples (single pass)")
            var previousTs = samples.first().timestampMs
            for (sample in samples) {
                val deltaMs = (sample.timestampMs - previousTs).coerceAtLeast(0)
                if (deltaMs > 0) delay(deltaMs)
                onSample(sample)
                previousTs = sample.timestampMs
            }
            Log.i(TAG, "playOnce — dataset complete")
        }
    }

    fun start(scope: CoroutineScope, onSample: (AccelerometerSample) -> Unit) {
        loadDataset()
        if (samples.isEmpty()) {
            Log.w(TAG, "Dataset is empty — simulator not started")
            return
        }
        stop()
        job = scope.launch(Dispatchers.Default) {
            Log.i(TAG, "Simulator started — replaying ${samples.size} samples in a loop")
            while (true) {
                var previousTs = samples.first().timestampMs
                for (sample in samples) {
                    val deltaMs = (sample.timestampMs - previousTs).coerceAtLeast(0)
                    if (deltaMs > 0) delay(deltaMs)
                    onSample(sample)
                    previousTs = sample.timestampMs
                }
                Log.i(TAG, "Dataset loop complete — pausing before next iteration")
                delay(2000)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    val isRunning: Boolean get() = job?.isActive == true

    companion object {
        private const val TAG = "SafeGuard/Simulator"
    }
}