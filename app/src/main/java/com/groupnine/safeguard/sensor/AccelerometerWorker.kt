package com.groupnine.safeguard.sensor

import android.Manifest
import android.content.Context
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.groupnine.safeguard.data.IncidentTypes

class AccelerometerWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun doWork(): Result {
        val magnitude = inputData.getFloat("motion", 0f)
        val fallDetected = magnitude > 0f
        if (fallDetected) {
            Log.i("SafeGuard", "Detected fall from accelerometer")
        }
        return Result.success(workDataOf(
            "fall_detected" to fallDetected,
            "type" to IncidentTypes.FALL_DETECTED
        ))
    }
}