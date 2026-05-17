package com.groupnine.safeguard.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.groupnine.safeguard.MainActivity
import com.groupnine.safeguard.R
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

// Sensor Foreground Service to register sensor listeners
class SensorService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var lastTrigger: Long = 0L
    private var baselineMagnitude: Float = 9.8f   // estimated gravity at rest
    private var sampleCount: Int = 0

    @Volatile
    private var isRecording = false
    private var audioRecord: AudioRecord? = null

    @RequiresPermission(allOf=arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            this.startForeground(
                1,
                createNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        }
        else {
            this.startForeground(1, createNotification())
        }

        this.startAccelerometer()
        this.startMicrophone()

        return START_STICKY
    }

    @RequiresPermission(allOf=arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
    private fun startMicrophone() {
        if (this.isRecording) return

        val sampleRate = 16000
        val bufferSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        // Initialise microphone recording
        this.audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
        this.audioRecord?.startRecording()
        this.isRecording = true

        // Run in thread to avoid blocking main thread
        Thread { this.handleMicrophone(bufferSize) }.start()
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun handleMicrophone(bufferSize: Int, sampleRate: Int = 16000) {
        val buffer = ShortArray(bufferSize / 2)
        val windowSamples = ArrayDeque<Short>()
        val windowSize = sampleRate * 5

        var recordingTriggered = false
        var tempFile: File? = null
        var output: FileOutputStream? = null

        while (this.isRecording) {
            val read = this.audioRecord?.read(buffer, 0, buffer.size) ?: 0
            if (read <= 0) continue

            // Add last frame to samples
            for (i in 0 until read) { windowSamples.addLast(buffer[i]) }
            // Remove first frames when samples > 5 seconds
            while (windowSamples.size > windowSize) { windowSamples.removeFirst() }

            // Calculate root mean square to avoid false positives
            val sum = windowSamples.sumOf { it.toDouble() * it }
            val rms = kotlin.math.sqrt(sum / windowSamples.size)

            // TODO: Adjust thresholds
            // Write recording snippet to file
            if (rms > 2000 && !recordingTriggered) {
                recordingTriggered = true
                tempFile = File(filesDir, "audio_${System.currentTimeMillis()}.pcm")
                output = tempFile.outputStream()

                for (sample in windowSamples) {
                    val bytes = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
                    bytes.putShort(sample)
                    output.write(bytes.array())
                }
            }

            if (recordingTriggered) {
                val bytes = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until read) { bytes.putShort(buffer[i]) }
                output?.write(bytes.array())

                if (windowSamples.size >= windowSize) {
                    output?.close()
                    this.enqueueWorker<String, AudioWorker>(tempFile!!.absolutePath, "audio")

                    recordingTriggered = false
                    tempFile = null
                    output = null
                }
            }
        }

        output?.close()
    }

    private fun startAccelerometer() {
        this.sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        this.accelerometer = this.sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (this.accelerometer == null) return
        this.sensorManager.registerListener(this, this.accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun handleAccelerometer(magnitude: Float) {
        val now = System.currentTimeMillis()

        // Build a running baseline from the first 10 readings (device at rest, ~2 seconds)
        if (sampleCount < 10) {
            baselineMagnitude = (baselineMagnitude * sampleCount + magnitude) / (sampleCount + 1)
            sampleCount++
            return
        }

        // Cooldown: don't trigger more than once every 5 seconds
        if (now - this.lastTrigger < 5000) return

        // ⚠️ FALL DETECTION THRESHOLD — adjust this value before production:
        //   Low  (0.2f) = triggers on any slight movement, good for emulator testing
        //   High (10f)  = triggers only on strong falls, good for real device
        val FALL_THRESHOLD = 0.2f
        if (magnitude > baselineMagnitude + FALL_THRESHOLD) {
            this.lastTrigger = now
            this.enqueueWorker<Float, AccelerometerWorker>(magnitude, "motion")
        }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        // Convert delta coordinates into scalar
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val magnitude = sqrt(x * x + y * y + z * z)
        this.handleAccelerometer(magnitude)
    }

    // Generic worker queueing function
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private inline fun <T, reified W : ListenableWorker> enqueueWorker(value: T, name: String) {
        val data = workDataOf(name to value)
        val request = OneTimeWorkRequestBuilder<W>().setInputData(data).build()
        val manager = WorkManager.getInstance(this)

        manager.enqueue(request)
        manager.getWorkInfoByIdLiveData(request.id).observeForever { info ->
            if (info?.state?.isFinished != true) return@observeForever
            val fallDetected = info.outputData.getBoolean("fall_detected", false)
            if (fallDetected) openEmergencyPrompt()
        }
    }

    @SuppressLint("FullScreenIntentPolicy")
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun openEmergencyPrompt() {
        EmergencySessionManager.startCountdown()

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "emergency_prompt")
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            1002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "emergency_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Fall detected")
            .setContentText("Checking for emergency")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(pendingIntent, true)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()

        NotificationManagerCompat.from(this).notify(1002, notification)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onTaskRemoved(rootIntent: Intent?) {
        val restartIntent = Intent(applicationContext, SensorService::class.java)
        restartIntent.setPackage(packageName)

        val restartService = PendingIntent.getService(
            this,
            1,
            restartIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        alarmManager.set(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + 1000,
            restartService
        )

        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        this.isRecording = false

        this.audioRecord?.stop()
        this.audioRecord?.release()
        this.audioRecord = null

        this.sensorManager.unregisterListener(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // Create permanent notification to display when sensors are enabled
    private fun createNotification(): Notification {
        val channelId = "sensor_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Sensor Tracking",
                NotificationManager.IMPORTANCE_LOW
            )

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Monitoring your health")
            .setContentText("Running in the background")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .build()
    }
}