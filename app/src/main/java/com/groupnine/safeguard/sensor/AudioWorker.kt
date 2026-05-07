package com.groupnine.safeguard.sensor

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.File

class AudioWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val path = inputData.getString("audio") ?: return Result.failure()
        val audioFile = File(path)

        try {
            // Do work
            return Result.success()
        }
        finally {
            audioFile.delete()
        }
    }
}