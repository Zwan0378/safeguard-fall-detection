package com.groupnine.safeguard.sensor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.groupnine.safeguard.R
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

// Sensor Foreground Service to register sensor listeners
class SensorService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var lastTrigger: Long = 0L

    @Volatile
    private var isRecording = false
    private var audioRecord: AudioRecord? = null

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    override fun onCreate() {
        super.onCreate()

        this.startForeground(1, createNotification())

        // Start recording accelerometer and microphone sensor data
        this.startAccelerometer()
        this.startMicrophone()
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun startMicrophone() {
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
                tempFile = File(filesDir, "audio_${System.currentTimeMillis()}.wav")
                output = tempFile.outputStream()

                for (sample in windowSamples) {
                    val bytes = ByteBuffer.allocate(2)
                    bytes.putShort(sample)
                    output.write(bytes.array())
                }
            }

            if (recordingTriggered) {
                val bytes = ByteBuffer.allocate(read * 2)
                for (i in 0 until read) { bytes.putShort(buffer[i]) }

                output?.write(bytes.array())

                if (windowSamples.size >= windowSize) {
                    output?.close()
                    enqueueWorker<String, AudioWorker>(tempFile!!.absolutePath, "audio")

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

    private fun handleAccelerometer(magnitude: Float) {
        val now = System.currentTimeMillis()
        if (now - this.lastTrigger < 3000) return

        // TODO: Handle accelerometer reading
        if (magnitude > 20f) this.enqueueWorker<Float, AccelerometerWorker>(magnitude, "motion")
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        // Convert delta coordinates into scalar
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val magnitude = kotlin.math.sqrt(x * x + y * y + z * z)
        this.handleAccelerometer(magnitude)
    }

    // Generic worker queueing function
    private inline fun <T, reified W : ListenableWorker> enqueueWorker(value: T, name: String) {
        val data = workDataOf(name to value)
        val request = OneTimeWorkRequestBuilder<W>().setInputData(data).build()
        WorkManager.getInstance(this).enqueue(request)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onDestroy() {
        this.sensorManager.unregisterListener(this)

        this.isRecording = false
        this.audioRecord?.stop()
        this.audioRecord?.release()
        this.audioRecord = null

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