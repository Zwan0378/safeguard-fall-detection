package com.groupnine.safeguard.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.groupnine.safeguard.MainActivity
import com.groupnine.safeguard.R
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.data.IncidentRepository
import com.groupnine.safeguard.data.IncidentTypes
import com.groupnine.safeguard.data.PreferencesRepository
import com.groupnine.safeguard.data.emergency.SosBroadcastRepository
import com.groupnine.safeguard.data.local.AppDatabase
import com.groupnine.safeguard.location.LocationHelper
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class SensorService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var lastTrigger: Long = 0L
    private var baselineMagnitude: Float = 9.8f
    private var sampleCount: Int = 0

    private val ringBuffer = ShortArray(BUFFER_SIZE)
    private var ringIndex = 0
    private var ringFilled = 0

    private var baseline = 100.0
    private val alpha = 0.01
    private var lastEnqueueTime = 0L

    private var recordingTriggered = false
    private var tempFile: File? = null
    private var output: FileOutputStream? = null

    @Volatile
    private var isRecording = false
    private var audioRecord: AudioRecord? = null

    private var sensorSimulator: SensorSimulator? = null
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @RequiresPermission(allOf = [Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS])
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            this.startForeground(
                1,
                createNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            this.startForeground(1, createNotification())
        }

        this.startAccelerometer()
        this.startMicrophone()

        serviceScope.launch {
            val prefsRepo = PreferencesRepository(
                AppDatabase.getInstance(applicationContext).appPreferencesDao()
            )
            prefsRepo.observePreferences()
                .map { it.demoTriggerCount }
                .distinctUntilChanged()
                .drop(1)
                .collect { newCount ->
                    Log.i("SafeGuard", "Demo trigger received (count=$newCount)")
                    delay(800)
                    playDemoFallOnce()
                }
        }

        EmergencySessionManager.onCancel = {
            CoroutineScope(Dispatchers.IO).launch {
                val uid = Session.currentUser.value?.uid ?: return@launch
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .update("status", "SAFE")
            }
        }

        EmergencySessionManager.onFinalTrigger = { type ->
            CoroutineScope(Dispatchers.IO).launch {
                Log.i("SafeGuard", "Countdown finished, escalating to ALERT and sending SOS Broadcast")

                val uid = Session.currentUser.value?.uid
                if (uid != null) {
                    FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(uid)
                        .update("status", "ALERT")
                }

                val activeUser = Session.currentUser.value
                val seniorName = activeUser?.name ?: "Unknown"
                val carerUids = activeUser?.carers?.map { it.uid } ?: emptyList()

                val location = LocationHelper.getCurrentLocation(applicationContext)
                val locationString = location?.let { "${it.latitude},${it.longitude}" }

                if (activeUser == null || location == null) return@launch

                val response = SosBroadcastRepository.broadcastSos(activeUser.uid, location.latitude, location.longitude)
                Log.i("SafeGuard", "Broadcast Response: $response")

                val dao = AppDatabase.getInstance(applicationContext).incidentDao()
                val repo = IncidentRepository(dao)
                repo.recordIncident(
                    type = type,
                    seniorName = seniorName,
                    location = locationString,
                    carerUids = carerUids
                )

                delay(60_000)
                if (uid != null) {
                    FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(uid)
                        .update("status", "SAFE")
                    Log.i("SafeGuard", "Auto-reset status to SAFE after 60s")
                }
            }
        }

        return START_STICKY
    }

    @RequiresPermission(allOf = [Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS])
    private fun startMicrophone() {
        if (this.isRecording) return

        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        this.audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
        this.audioRecord?.startRecording()
        this.isRecording = true

        Thread { this.handleMicrophone(bufferSize) }.start()
    }

    @RequiresPermission(allOf = [Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS])
    private fun handleMicrophone(bufferSize: Int) {
        val buffer = ShortArray(bufferSize / 2)
        var spikeState = 0
        var spikeTime = 0L
        var shouldSend = false
        var silentReads = 0

        while (this.isRecording) {
            val read = this.audioRecord?.read(buffer, 0, buffer.size) ?: 0
            if (read < 0) {
                Log.e("SafeGuard", "AudioRecord error: $read, state=${audioRecord?.state}")
                continue
            }
            if (read == 0) {
                Log.w("SafeGuard", "AudioRecord returned 0 (no audio data)")
                continue
            }

            var maxSample = 0
            for (i in 0 until read) {
                maxSample = max(maxSample, abs(buffer[i].toInt()))
            }

            if (maxSample == 0) silentReads++
            else silentReads = 0

            if (silentReads > 50) {
                this.audioRecord?.stop()
                this.audioRecord?.release()

                this.audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.UNPROCESSED,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )

                this.audioRecord?.startRecording()
                continue
            }

            for (i in 0 until read) {
                ringBuffer[ringIndex] = buffer[i]
                ringIndex = (ringIndex + 1) % BUFFER_SIZE
                if (ringFilled < BUFFER_SIZE) ringFilled++
            }

            var sum = 0.0
            for (i in 0 until read) {
                val v = buffer[i].toDouble()
                sum += v * v
            }
            val rms = sqrt(sum / read)

            if (spikeState == 0) {
                baseline = baseline * (1 - alpha) + rms * alpha
                baseline = baseline.coerceAtLeast(100.0)
            }
            val spikeThreshold = baseline * 3.0
            val now = System.currentTimeMillis()

            if (rms > spikeThreshold && rms > 500) {
                if (spikeState == 0) {
                    spikeState = 1
                    spikeTime = now
                }
            }

            if (spikeState == 1 && now - spikeTime > 300) {
                spikeState = 0
                if (ringFilled > 0) {
                    shouldSend = true
                }
            }

            val canEnqueue = now - lastEnqueueTime >= ENQUEUE_COOLDOWN_MS
            if (!recordingTriggered && canEnqueue && shouldSend) {
                recordingTriggered = true
                lastEnqueueTime = now
                shouldSend = false

                val name = "audio_${now}.pcm"
                Log.i("SafeGuard", "Saving 5s audio buffer to $name")

                tempFile = File(filesDir, name)
                output = tempFile!!.outputStream()

                val outputArray = ShortArray(ringFilled)

                var j = ringIndex - ringFilled
                if (j < 0) j += BUFFER_SIZE

                for (i in 0 until max(ringFilled, 1)) {
                    outputArray[i] = ringBuffer[(j + i) % BUFFER_SIZE]
                }

                val byteBuffer = ByteBuffer
                    .allocate(ringFilled * 2)
                    .order(ByteOrder.LITTLE_ENDIAN)
                for (s in outputArray) {
                    byteBuffer.putShort(s)
                }
                output!!.write(byteBuffer.array())
                output!!.close()
                output = null

                enqueueWorker<String, AudioWorker>(tempFile!!.absolutePath, "audio")

                recordingTriggered = false
                tempFile = null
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

    @SuppressLint("MissingPermission")
    private fun playDemoFallOnce() {
        val sim = sensorSimulator ?: SensorSimulator(applicationContext).also {
            sensorSimulator = it
        }
        sim.playOnce(serviceScope) { sample ->
            handleAccelerometer(sample.magnitude)
        }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun handleAccelerometer(magnitude: Float) {
        val now = System.currentTimeMillis()

        if (sampleCount < 10) {
            baselineMagnitude = (baselineMagnitude * sampleCount + magnitude) / (sampleCount + 1)
            sampleCount++
            return
        }

        if (now - this.lastTrigger < 5000) return

        val FALL_THRESHOLD = 0.2f
        if (magnitude > baselineMagnitude + FALL_THRESHOLD) {
            this.lastTrigger = now
            this.enqueueWorker<Float, AccelerometerWorker>(magnitude, "motion")
        }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val magnitude = sqrt(x * x + y * y + z * z)
        this.handleAccelerometer(magnitude)
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private inline fun <T, reified W : ListenableWorker> enqueueWorker(value: T, name: String) {
        val data = workDataOf(name to value)
        val request = OneTimeWorkRequestBuilder<W>().setInputData(data).build()
        val manager = WorkManager.getInstance(this)

        manager.enqueue(request)
        Handler(Looper.getMainLooper()).post {
            manager.getWorkInfoByIdLiveData(request.id).observeForever { info ->
                val fallDetected = info?.outputData?.getBoolean("fall_detected", false)
                val type = (info?.outputData?.keyValueMap?.get("type") ?: IncidentTypes.MANUAL_SOS) as String
                if (fallDetected == true) openEmergencyPrompt(type)
            }
        }
    }

    @SuppressLint("FullScreenIntentPolicy")
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun openEmergencyPrompt(type: String) {
        EmergencySessionManager.startCountdown(type)

        val uid = Session.currentUser.value?.uid
        if (uid != null) {
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .update("status", "PENDING")
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "emergency_prompt")
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            1002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "emergency_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Fall detected")
            .setContentText("Click here to view or cancel the alarm")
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

        sensorSimulator?.stop()
        sensorSimulator = null
        serviceScope.cancel()

        this.sensorManager.unregisterListener(this)
        AudioModel.close()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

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

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val WINDOW_SECONDS = 5
        private const val BUFFER_SIZE = SAMPLE_RATE * WINDOW_SECONDS
        private const val ENQUEUE_COOLDOWN_MS = 5000L
    }
}