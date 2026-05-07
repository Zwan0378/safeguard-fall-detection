package com.groupnine.safeguard.sensor

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class AudioWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    private var model: Interpreter? = null

    override fun doWork(): Result {
        // Load audio file and AI model
        val path = inputData.getString("audio") ?: return Result.failure()
        this.loadModelFile()?.let { this.model = Interpreter(it) }
        val audioFile = File(path)

        try {
            if (this.model == null) return Result.failure()

            val input = this.preprocessAudio(audioFile)
            val output = Array(1) { FloatArray(NUM_CLASSES) }

            this.model!!.run(input, output)
            val result = this.interpret(output)

            return Result.success()
        }
        finally {
            // Guarantee model and audio file closure
            this.model?.close()
            audioFile.delete()
        }
    }

    private fun preprocessAudio(file: File): Array<FloatArray> {
        // Convert audio into array of float arrays
        return arrayOf()
    }

    private fun interpret(output: Array<FloatArray>): String {
        // Interpret result into classification
        return "FALL"
    }

    private fun loadModelFile(): MappedByteBuffer? {
        try {
            // Load model from /src/assets/model.tflite
            val fileDescriptor = applicationContext.assets.openFd("model.tflite")

            val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
            val fileChannel = inputStream.channel

            return fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                fileDescriptor.startOffset,
                fileDescriptor.declaredLength
            )
        }
        catch(_: Error) {
            return null;
        }
    }

    companion object {
        const val NUM_CLASSES = 3
    }
}