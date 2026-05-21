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

# Running the App
This app requires two devices to run, one as the Carer actor and one as the Senior actor.
You can pair the two by navigating to the `Pair with Carer` page on the Senior actor and `Add Senior` on the Carer actor.

You can set up a mock location via Extended Controls → Location so the SOS broadcast can capture GPS coordinates.
On first launch and when you click `Enable Emergency Features`, grant the requested location, microphone, and notification permissions.

The accelerometer has a toggle in the `Profile` page which enables simulating inputs using a CSV.

The app also requires microphone access from the Senior actor in order to record sounds and run the ML noise model.
This will be requested when you click `Enable Emergency Features` on the Senior actor side.