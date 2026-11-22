# SafeGuard — Fall Detection System

## Overview

SafeGuard is an Android app that monitors elderly users (seniors) for fall events using two parallel detection pipelines: **accelerometer-based motion detection** and **audio-based sound detection**. When a fall is detected, a countdown prompt is shown to the senior, who can cancel it within the grace period. If not cancelled, an SOS alert is broadcast to all linked carers.

### Key Features

- **Two fall detection pipelines** running in a foreground service: accelerometer impact detection and an on-device audio model (TFLite, Mel spectrogram input)
- **Manual SOS button** on the Senior dashboard with a 5-second countdown
- **Push alerts to carers** through a Firebase Cloud Function and Firebase Cloud Messaging
- **Emergency Reporting screen** with the senior's live GPS location on an OpenStreetMap (osmdroid) map and the nearest hospitals from the Overpass API
- **QR code pairing** between seniors and carers, backed by short-lived pairing codes
- **Incident history** with date picker, filter and search, cached locally in Room
- **Profile, change password and forgot password** with Firebase Auth; profile and preferences (dark mode, notifications) cached in Room
- **Demo Trigger** that replays a recorded accelerometer CSV to test the full SOS flow without dropping the phone

### Tech Stack

| Area | Technology |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, WorkManager |
| Local storage | Room (KSP) |
| Backend | Firebase Auth, Cloud Firestore, Firebase Cloud Messaging, Cloud Functions (Python) |
| ML | TensorFlow / Keras CNN trained with librosa features, deployed as TFLite (LiteRT) with JTransforms for FFT |
| Location and maps | Google Play Services Location, osmdroid, Overpass API |
| Camera and QR | CameraX, ML Kit Barcode Scanning, QR code generator |
| Networking | Retrofit, Gson |

---

## User Roles

| Role | Description |
|---|---|
| **Senior** | The monitored user. Wears the phone so the app can detect falls via accelerometer and microphone. Receives an in-app countdown prompt when a fall is detected and can cancel the alert within the grace period. |
| **Carer** | The responder. Receives a push notification when a senior's SOS is confirmed. Views the senior's real-time location, nearest hospital, and contact details on the Emergency Reporting screen. |

A carer can monitor multiple seniors. A senior can be linked to multiple carers.

---

## Environment and App Setup

### Android

- A recent Android Studio that supports Android Gradle Plugin 9.1
- JDK 21 for Gradle (the app itself targets Java 11 bytecode)
- Kotlin 2.3 with Jetpack Compose and KSP

The app installs on Android 7.0+ (API 24), but is recommended to run with Android 13+ (API 33) for full functionality. Runtime notification permissions, full-screen emergency intent, and typed microphone foreground service all depend on API 33. The device must also include Google Play services, which is required for Firebase Cloud Messaging.

### Firebase

You will need to set up a Firebase project and obtain the Firebase configuration file (`google-services.json`). Place this file in the `/app/` folder.

The app uses the following Firestore collections:

| Collection | Purpose |
|---|---|
| `users` | Stores user profiles, linked seniors/carers, and current status (`SAFE` / `PENDING` / `ALERT`) |
| `incidents` | Records each triggered SOS with type, location, timestamp, and senior/carer UIDs |
| `pairing_codes` | Short-lived codes (10 minutes) a senior shows as a QR code so a carer can link to them |

### Firebase Cloud Functions

You will also need to set up a Cloud Functions endpoint in your Firebase project and update the API URL in `data/emergency/SosBroadcastRepository.kt`. You can deploy the function directly from the `/functions/` folder. Note that a **Blaze (pay-as-you-go)** project is required to deploy and use Cloud Functions.

---

## Project Structure

```
app/src/main/
├── assets/                 # model.tflite (audio model), falls_dataset.csv (Demo Trigger data)
└── java/com/groupnine/safeguard/
    ├── api/                # Retrofit API for the SOS Cloud Function
    ├── data/               # Repositories, Firebase auth, emergency data, Room database (local/)
    ├── location/           # GPS helper
    ├── messaging/          # FCM notification service
    ├── navigation/         # App navigation graph
    ├── scanner/            # QR code scanner
    ├── sensor/             # SensorService, audio/accelerometer workers, CSV simulator, countdown manager
    ├── session/            # Signed-in session state
    └── ui/                 # Compose screens, components, theme and ViewModels
functions/                  # Firebase Cloud Function (Python) that sends SOS pushes to linked carers
model/                      # Audio model training and test scripts
```

---

## Fall Detection Architecture

```
┌─────────────────────────────────────────────────────────┐
│                     SensorService                       │
│  (Foreground Service — always running in background)    │
├────────────────────────┬────────────────────────────────┤
│   Accelerometer Loop   │       Microphone Loop          │
│   (onSensorChanged)    │   (continuous audio capture)   │
│         │              │            │                   │
│  magnitude > baseline  │   RMS spike > baseline × 3    │
│    + FALL_THRESHOLD    │        + 300 ms silence        │
│         │              │            │                   │
│  AccelerometerWorker   │       AudioWorker              │
│  (WorkManager)         │  (ML model — Mel spectrogram)  │
└────────────────────────┴────────────────────────────────┘
                          │
                  fall_detected = true
                          │
              EmergencySessionManager.startCountdown()
                          │
              EmergencyPromptScreen (30s countdown)
                          │
           ┌──────────────┴──────────────┐
           │ Cancelled by senior         │ Countdown expired
           │ → status reset to SAFE      │ → SOS broadcast to carers
           └─────────────────────────────┘
```

The two pipelines run **independently** — either one can trigger the emergency countdown on its own. The senior can also press the SOS button on their dashboard, which starts the same flow with a 5-second countdown. After an SOS is sent, the senior's status is automatically reset to `SAFE` after 60 seconds.

---

## Accelerometer Threshold: `FALL_THRESHOLD = 3.5f`

### Where it is used

**File:** `app/src/main/java/com/groupnine/safeguard/sensor/SensorService.kt`, line 343

```kotlin
val FALL_THRESHOLD = 3.5f
if (magnitude > baselineMagnitude + FALL_THRESHOLD) {
    this.lastTrigger = now
    this.enqueueWorker<Float, AccelerometerWorker>(magnitude, "motion")
}
```

### What the magnitude represents

The accelerometer returns the raw acceleration vector `(x, y, z)` in **m/s²**, including Earth's gravity. The magnitude is the vector length:

```
magnitude = sqrt(x² + y² + z²)
```

For a phone lying completely still, gravity pulls along one axis, so:

```
magnitude ≈ sqrt(0² + 0² + 9.81²) ≈ 9.81 m/s²
```

This holds true regardless of how the phone is oriented — the magnitude at rest is always approximately **9.81 m/s²** (1 g).

### How `baselineMagnitude` is calculated

On startup, the service initialises `baselineMagnitude = 9.8f` and refines it using the first 10 accelerometer readings via a running average:

```kotlin
private var baselineMagnitude: Float = 9.8f
private var sampleCount: Int = 0

if (sampleCount < 10) {
    baselineMagnitude = (baselineMagnitude * sampleCount + magnitude) / (sampleCount + 1)
    sampleCount++
    return
}
```

After 10 samples the baseline is frozen. It represents the phone's average resting acceleration, accounting for minor sensor bias.

### How `3.5f` was derived

`FALL_THRESHOLD = 3.5f` means the trigger fires when the measured magnitude exceeds the calibrated baseline by more than **3.5 m/s²**:

```
Trigger condition:  magnitude  >  baselineMagnitude + 3.5
                  ≈ 9.81 + 3.5
                  ≈ 13.31 m/s²
```

This value was chosen to filter out normal daily activity while remaining sensitive enough to detect genuine fall impacts. The original development value of `0.2f` was intentionally low for demo purposes (any gentle tap could trigger it), which causes excessive false positives in real use.

### Why `3.5f` is appropriate

Typical real-world accelerometer magnitudes on a phone:

| Scenario | Magnitude (m/s²) | Δ above resting | Triggers at 3.5f? |
|---|---|---|---|
| Phone at rest | ~9.81 | 0 | ❌ |
| Phone vibration / notification | ~9.9–10.2 | ~0.1–0.4 | ❌ |
| Picking up phone from table | ~10.5–12.0 | ~0.7–2.2 | ❌ |
| Walking (average step) | ~10.0–13.0 | ~0.2–3.2 | ❌ |
| Running | ~12.0–18.0 | ~2.2–8.2 | ✅ (partial) |
| Sitting down quickly | ~13.0–18.0 | ~3.2–8.2 | ✅ (partial) |
| A real fall (free-fall → impact) | ~20.0–50.0+ | ~10.2–40+ | ✅ |

A threshold of **3.5 m/s²** above the resting baseline (~13.3 m/s² total) effectively filters out normal daily movement — including walking — while still catching the abrupt acceleration spike that precedes a genuine fall impact.

### Threshold comparison

| Value | Use case | Notes |
|---|---|---|
| `0.2f` | Development / demo only | Triggers on any slight movement, not suitable for real use |
| `2.0f` | High sensitivity | May still false-positive on running/jumping |
| **`3.5f` (current)** | **Balanced** | **Filters daily activity, catches real falls** |
| `5.0f` | High specificity | Better for production; may miss slow or low-impact falls |

> Note: Because the accelerometer is only one of two independent detection pipelines (the audio ML model runs a separate check), setting this threshold conservatively reduces unnecessary audio processing and worker allocations without meaningfully increasing missed-fall risk.

---

## Audio Detection Parameters

**File:** `app/src/main/java/com/groupnine/safeguard/sensor/AudioWorker.kt`

| Constant | Value | Meaning |
|---|---|---|
| `SR` | 16000 Hz | Microphone sample rate |
| `WINDOW_SIZE` | 0.5 s | Analysis window per inference pass |
| `HOP_SIZE` | 0.1 s | Step between consecutive windows |
| `SILENCE_THRESHOLD` | 1e-4 | Energy floor — silent frames are skipped |
| `threshold` (in `detectFall`) | 0.7 | ML model confidence required per window |
| `required` (in `detectFall`) | 3 | Consecutive confident windows needed to confirm a fall |

The audio model runs on a **Mel spectrogram** (64 mel bins × 64 time frames) fed into a TFLite model. A fall is confirmed only if **3 or more consecutive windows** each score above **0.7** confidence.

---

## Audio Model Training

The audio model in `app/src/main/assets/model.tflite` was trained with the scripts in `/model/`:

| File | Purpose |
|---|---|
| `model/model.py` | Splits labelled audio clips into 0.5 s windows, converts them to 64 × 64 Mel spectrograms with librosa, trains a small Keras CNN and exports it to TFLite |
| `model/model_test.py` | Runs the exported TFLite model over test clips using the same windowing and the same 3-consecutive-window rule as the app |

The scripts expect a local `data/` folder of audio clips and write the model to a local path; update the paths in both files before running them. The audio dataset is not included in this repository.

---

## Known Limitations

| Limitation | Detail |
|---|---|
| Frozen baseline | `baselineMagnitude` is calibrated only from the first 10 samples at startup and never updated again. If the phone is in motion when the service starts, the baseline will be skewed. |
| Accelerometer worker passthrough | `AccelerometerWorker` currently returns `fall_detected = true` for any non-zero magnitude passed to it. All real filtering happens via `FALL_THRESHOLD` in `SensorService`. |
| 5-second cooldown | After a fall is detected, the accelerometer path is suppressed for 5 seconds (`lastTrigger` cooldown), preventing rapid re-triggering. |
| No free-fall phase detection | The current threshold only checks for the impact spike. A more robust implementation would also detect the preceding free-fall phase (magnitude dropping near 0 m/s²). |
| Auto-reset after 60 seconds | If the SOS is sent and no carer resolves the incident, the senior's status is automatically reset to `SAFE` after 60 seconds. |

---

## Running the App

This app requires two devices to run, one as the **Carer** actor and one as the **Senior** actor. You can pair the two by navigating to `Pair with Carer` on the Senior device and `Add Senior` on the Carer device.

You can set up a mock location via Extended Controls → Location so the SOS broadcast can capture GPS coordinates.

On first launch and when you click `Enable Emergency Features`, grant the requested location, microphone, and notification permissions. The app also requires microphone access from the Senior actor in order to record sounds and run the ML noise model.

The Senior can also test the flow with the **SOS button** on their dashboard.

The accelerometer has a **Demo Trigger** toggle in the `Profile` page, which simulates a fall using a preloaded CSV dataset instead of live sensor data. Use this to test the full SOS pipeline without physically dropping the device.
