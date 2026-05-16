package com.groupnine.safeguard.sensor

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class AccelerometerWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val magnitude = inputData.getFloat("motion", 0f)
        if (magnitude > 0f) {
            FallDetectionState.triggerFall()
        }
        return Result.success()
    }
}