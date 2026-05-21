# SafeGuard — Fall Detection System

## Overview

SafeGuard is an Android app that monitors elderly users (seniors) for fall events using two parallel detection pipelines: **accelerometer-based motion detection** and **audio-based sound detection**. When a fall is detected, a countdown prompt is shown to the senior, who can cancel it within the grace period. If not cancelled, an SOS alert is broadcast to all linked carers.

# Environment and App Setup
## Android
Android Studio (Ladybug or Newer)
JDK 11
Kotlin with Jetpack Compose and KSP

The app installs on Android 7.0+ (API 24), but is recommended to run with Android 13+ (API 33) for full functionality.
Runtime notification permissions, full-screen emergency intent and typed microphone foreground service all depend on API 33.
The device must also include Google Play services, which is required for Firebase Cloud Messaging.

## Firebase
You will need to set up Firebase project and obtain the Firebase configuration file (`google-services.json`).
This file will need to be placed in the `/app/` folder.

## Firebase Cloud Functions
You will also need to set up a new functions endpoint in your Firebase project, and change the API url in `data/emergency/SosBroadcastRepository.kt`.
You can deploy the function to Firebase directly from the `/functions/` folder.
Note that a Blaze project is required in order to deploy and use Cloud Functions.


## Accelerometer Threshold: `FALL_THRESHOLD = 0.2f`

### Where it is used

**File:** `app/src/main/java/com/groupnine/safeguard/sensor/SensorService.kt`, line 343

```kotlin
val FALL_THRESHOLD = 0.2f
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

### How `0.2f` was derived

`FALL_THRESHOLD = 0.2f` means the trigger fires when the measured magnitude exceeds the calibrated baseline by more than **0.2 m/s²**:

```
Trigger condition:  magnitude  >  baselineMagnitude + 0.2
                  ≈ 9.81 + 0.2
                  ≈ 10.01 m/s²
```

This value was set **intentionally low for development and demo purposes** so that a gentle tap or slight movement of the phone reliably triggers the fall alert pipeline during testing. It was not derived from biomechanical data.

### Why `0.2f` is too low for production

Typical real-world accelerometer magnitudes on a phone:

| Scenario | Magnitude (m/s²) | Δ above resting |
|---|---|---|
| Phone at rest | ~9.81 | 0 |
| Phone vibration / notification | ~9.9–10.2 | ~0.1–0.4 |
| Picking up phone from table | ~10.5–12.0 | ~0.7–2.2 |
| Walking (average step) | ~10.0–13.0 | ~0.2–3.2 |
| Running | ~12.0–18.0 | ~2.2–8.2 |
| Sitting down quickly | ~13.0–18.0 | ~3.2–8.2 |
| A real fall (free-fall → impact) | ~20.0–50.0+ | ~10.2–40+ |

With `FALL_THRESHOLD = 0.2f`, almost any movement — including picking up the phone or a brisk walk — will exceed the threshold and trigger `AccelerometerWorker`. This causes excessive false positives in real use.

### Recommended values for production

| Use case | Recommended `FALL_THRESHOLD` | Notes |
|---|---|---|
| High sensitivity (fewer missed falls) | `2.0f` | May still false-positive on running/jumping |
| Balanced (recommended starting point) | `3.5f` | Filters out normal daily activity |
| High specificity (fewer false alarms) | `6.0f` | May miss slow or low-impact falls |

**Recommended change:**

```kotlin
// Before (demo only)
val FALL_THRESHOLD = 0.2f

// After (production — balanced)
val FALL_THRESHOLD = 3.5f
```

A threshold of **3.5 m/s²** above the resting baseline (~13.3 m/s² total) effectively filters out normal daily movement while still catching the abrupt acceleration spike that precedes a genuine fall impact.

> Note: Because the accelerometer is only the **first gate** of a two-stage pipeline (the audio ML model runs a second, independent check), tuning the accelerometer threshold conservatively (higher value) reduces unnecessary audio processing and worker allocations without meaningfully increasing missed-fall risk.

---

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
              EmergencyPromptScreen (10s countdown)
                          │
           ┌──────────────┴──────────────┐
           │ Cancelled by senior         │ Countdown expired
           │ → status reset to SAFE      │ → SOS broadcast to carers
           └─────────────────────────────┘
```

---

# Running the App
This app requires two devices to run, one as the Carer actor and one as the Senior actor.
You can pair the two by navigating to the `Pair with Carer` page on the Senior actor and `Add Senior` on the Carer actor.

You can set up a mock location via Extended Controls → Location so the SOS broadcast can capture GPS coordinates.
On first launch and when you click `Enable Emergency Features`, grant the requested location, microphone, and notification permissions.

The accelerometer has a toggle in the `Profile` page which enables simulating inputs using a CSV.

The app also requires microphone access from the Senior actor in order to record sounds and run the ML noise model.
This will be requested when you click `Enable Emergency Features` on the Senior actor side.