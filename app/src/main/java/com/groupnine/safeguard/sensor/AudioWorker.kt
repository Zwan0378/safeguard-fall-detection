package com.groupnine.safeguard.sensor

import android.Manifest
import android.content.Context
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.groupnine.safeguard.data.IncidentTypes
import org.jtransforms.fft.DoubleFFT_1D
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.log10

class AudioWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    private var model: Interpreter? = null

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun doWork(): Result {
        Log.i("SafeGuard", "Loading audio fall detection model")
        val path = inputData.getString("audio") ?: return Result.failure()
        val audioFile = File(path)

        try {
            loadModelFile()?.let { this.model = Interpreter(it) }
            if (this.model == null) return Result.failure()

            val windows = preprocessAudio(audioFile)
            val predictions = mutableListOf<Float>()

            for (window in windows) {
                val output = Array(1){ FloatArray(1) }
                model!!.run(window, output)
                predictions.add(output[0][0])
            }

            val fallDetected = detectFall(predictions)
            if (fallDetected) {
                Log.i("SafeGuard", "Detected fall from microphone")
            }
            return Result.success(workDataOf(
                "fall_detected" to fallDetected,
                "type" to IncidentTypes.AUDIO_ALERT
            ))
        }
        catch (e: Exception) {
            Log.e("SafeGuard", e.toString())
            return Result.failure()
        }
        finally {
            model?.close()
            audioFile.delete()
        }
    }

    private fun preprocessAudio(file: File): List<Array<Array<Array<FloatArray>>>> {
        val audio = readAudio(file)
        val windowSamples = (WINDOW_SIZE * SR).toInt()
        val hopSamples = (HOP_SIZE * SR).toInt()
        val windows = mutableListOf<Array<Array<Array<FloatArray>>>>()
        var start = 0

        while (start+windowSamples <= audio.size) {
            val segment = audio.copyOfRange(start, start + windowSamples)
            val energy = segment.map { it * it }.average()

            if (energy > SILENCE_THRESHOLD) {
                val mel = generateMelSpectrogram(segment)
                val input = Array(1){ Array(64){ Array(64){ FloatArray(1) } } }

                for (i in 0 until 64) {
                    for (j in 0 until 64) {
                        input[0][i][j][0] = mel[i][j]
                    }
                }
                windows.add(input)
            }
            start += hopSamples
        }
        return windows
    }

    private fun readAudio(file: File): FloatArray {
        val bytes = file.readBytes()
        val pcm = ByteBuffer.wrap(bytes, 44, bytes.size-44)
            .order(ByteOrder.LITTLE_ENDIAN)
        val samples = FloatArray((bytes.size-44)/2)

        for (i in samples.indices) {
            samples[i] = pcm.short / 32768F
        }

        return samples
    }

    private fun generateMelSpectrogram(audio: FloatArray): Array<FloatArray> {
        val fftSize=1024
        val hop=512

        val mel = Array(N_MELS){ FloatArray(64) }
        val fft = DoubleFFT_1D(fftSize.toLong())

        var frame=0
        var start=0

        while (start + fftSize<=audio.size && frame < 64) {
            val data = DoubleArray(fftSize)
            for (i in 0 until fftSize) {
                data[i] = audio[start + i].toDouble()
            }
            fft.realForward(data)

            for (bin in 0 until N_MELS) {
                var power = 0.0
                val idx = (bin.toFloat() / N_MELS * fftSize / 2).toInt()
                if (idx < data.size - 1) power = data[idx] * data[idx]

                mel[bin][frame]= (10F * log10(power.toFloat() + 1e-10F))
            }

            frame++
            start+=hop
        }
        return mel
    }

    private fun detectFall(preds:List<Float>): Boolean {
        val threshold=0.7F
        val required=3
        var count=0

        for (p in preds) {
            if (p > threshold) count++
            else count = 0
            if(count >= required) return true
        }

        return false
    }

    private fun loadModelFile(): MappedByteBuffer? {
        return try {
            val fd = applicationContext.assets.openFd("model.tflite")
            FileInputStream(fd.fileDescriptor)
                .channel.map(
                FileChannel.MapMode.READ_ONLY,
                fd.startOffset,
                fd.declaredLength
            )

        }
        catch(e: Exception){
            e.printStackTrace()
            null
        }
    }

    companion object {
        const val SR = 16000
        const val N_MELS = 64
        const val WINDOW_SIZE = 0.5
        const val HOP_SIZE = 0.1
        const val SILENCE_THRESHOLD = 1e-4
    }
}