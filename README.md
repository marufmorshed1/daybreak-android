# Daybreak

**A quiet, thoughtful alarm clock for Android.**

Daybreak keeps the essentials close: a clear next-alarm view, simple repeat controls, and a calm ringing screen. Alarms run on the phone, so they do not depend on an internet connection.

> Android app · Kotlin · Jetpack Compose · Firebase sync setup in progress

## What it does

- Create, edit, enable, and remove multiple alarms.
- Repeat alarms on selected days, including weekday and weekend schedules.
- Choose a label, tone, snooze interval, vibration, and gradual volume rise.
- Snooze or stop an alarm from its full-screen alarm view or notification.
- Schedule alarms with Android's alarm service and restore them after reboot or time changes.
- Keep alarm settings on the phone; Firebase-backed cross-device sync is prepared separately.

## Screens and behavior

Daybreak uses a minimal light interface with a compact alarm list and a focused editor. When an alarm fires, the app starts a foreground audio service and presents alarm controls on the lock screen when Android allows it. If Android blocks the full-screen view, the alarm notification remains available.

## Build and run

### Requirements

- Android Studio with JDK 17
- Android SDK 36
- Android 8.0 (API 26) or newer

Open this project in Android Studio and run the `app` configuration on an Android device or emulator. From PowerShell, you can also build the debug APK and run the scheduler unit tests:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Firebase and device sync

The Firebase project is `daybreak-alarm-20261121`. Its default Cloud Firestore database uses Standard edition in Sydney (`australia-southeast1`), with deletion protection enabled. Firestore rules limit alarm records to their signed-in owner's UID and validate the alarm schema.

**Cross-device sign-in is not enabled yet.** Google Sign-In needs a support email for its OAuth consent setup; no support email has been added. Until that provider is enabled, alarms remain local to each phone.

When you are ready to enable sync:

1. Choose a support email and enable Google under Firebase Authentication.
2. Refresh the Android config file:

   ```powershell
   npx -y firebase-tools@latest apps:sdkconfig ANDROID 1:257584932071:android:8f266236fa08325ab3ee42 --out app/google-services.json --project daybreak-alarm-20261121
   ```

3. Add the release signing SHA-1 in Firebase if you distribute a release-signed build.
4. Build and install Daybreak on each phone, then sign in with the same Google account.

`app/google-services.json` is intentionally excluded from Git. The app can build in local-only mode without it. The Firebase project and app identifiers are in `.firebaserc` and this README.

Firestore Android persistence queues offline changes. While Daybreak is running online on another phone, its listener applies remote alarm changes. If Android stops the app in the background, it catches up when reopened; alarms already scheduled on that device continue locally.

## Privacy and security

- Alarm records are stored locally and are not included in Android backup or device transfer.
- Firestore access is denied by default outside `users/{uid}/alarms/{alarmId}`. Reads and writes require the matching authenticated UID, and writes must pass field and value checks.
- No server credentials, signing keys, or Firebase client config are stored in this repository.
- The Firebase project has no billing account attached. Standard Firestore has a free quota of 1 GiB storage, 50,000 reads/day, 20,000 writes/day, and 20,000 deletes/day. Usage beyond the free quota is not covered by the no-cost allowance.
- Exact alarms and notifications depend on Android permissions and device power settings. A force-stopped app cannot receive alarm broadcasts until it is opened again.

## Project structure

```text
app/src/main/java/com/daybreak/alarm/
├── alarms/       Alarm scheduling and broadcast receivers
├── data/          Local alarm storage and Firebase repository
├── model/         Alarm schedule and next-occurrence logic
├── ringing/       Lock-screen activity and alarm audio service
└── ui/            Compose screens and theme
```

`firestore.rules` contains the deployed Firestore rules. `app/src/test` contains unit tests for alarm scheduling.

## License

No license has been added yet. All rights are reserved by the project owner.
