package com.groupnine.safeguard.sensor

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

object AudioModel {
    var model: Interpreter? = null

    fun get(context: Context): Interpreter {
        if (this.model == null) {
            loadModelFile(context)?.let { this.model = Interpreter(it) }
        }
        return this.model!!
    }

    fun close() {
        this.model?.close()
        this.model = null
    }

    private fun loadModelFile(context: Context): MappedByteBuffer? {
        return try {
            val fd = context.assets.openFd("model.tflite")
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
}