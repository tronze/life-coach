# LifeCoach Health Connect Android App

Native Android implementation of LifeCoach.

## Stack

- Kotlin
- Jetpack Compose + Material 3
- Health Connect Jetpack SDK (`androidx.health.connect:connect-client`)
- MVVM-style state flow with a small repository layer

## What It Shows

- Local schedules and todos stored on-device
- Local chat history stored on-device
- OpenAI API coach replies using `backend/.env` at build time
- Health Connect permission request flow for stress-related heart signals
- Heart rate, resting heart rate, and heart-rate variability stress analysis

## Running

Open the `android/` directory in Android Studio, let Gradle sync, and run the `app` configuration on a physical Android device.

Health Connect support depends on Android version, the Health Connect provider, installed health apps, and user-approved permissions. Real data is usually easiest to verify on a device that already has Google Fit, Samsung Health, Fitbit, or a similar source connected to Health Connect.

## Notes

- The app requests read permissions only.
- Stress signals are read locally from Health Connect.
- The OpenAI API key is read from `../backend/.env` into `BuildConfig` during local builds.
- Health Connect can usually read up to 30 days before the first permission grant by default. Historical access is declared separately in the manifest.
