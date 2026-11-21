# Daybreak

**A quiet Android alarm clock for a gentler start to the day.**

Daybreak keeps alarm setup simple while making the important details easy to reach: the next alarm, repeat days, sound, snooze, vibration, and a gradual volume rise. Alarms are scheduled on the phone and continue to work offline. Sign in with the same account on each phone to sync schedules through Firebase. Google and email/password sign-in are available; phone sign-in is included in the app but requires Firebase SMS billing to be enabled first.

## A look at Daybreak

<table>
  <tr>
    <td align="center"><img src="docs/images/home.png" width="250" alt="Daybreak home screen with the next-alarm card and empty alarm list" /><br /><strong>Home</strong><br /><sub>Live capture from the Android build</sub></td>
    <td align="center"><img src="docs/images/alarm-editor-preview.svg" width="250" alt="Illustrated preview of the alarm editor" /><br /><strong>Alarm editor</strong><br /><sub>Screen preview based on the Compose UI</sub></td>
    <td align="center"><img src="docs/images/ringing-preview.svg" width="250" alt="Illustrated preview of the full-screen alarm controls" /><br /><strong>Ringing view</strong><br /><sub>Screen preview based on the Compose UI</sub></td>
  </tr>
</table>

## Features

- Create, edit, enable, and delete multiple alarms.
- Repeat on selected weekdays, weekends, or any combination of days.
- Set a label, alarm tone, snooze interval, vibration, and gentle volume rise.
- Ring with a full-screen alarm view and notification actions to stop or snooze.
- Schedule alarms locally with Android's alarm service; restore them after reboot, time changes, and app updates.
- Keep alarms available offline, then sync across signed-in devices with Cloud Firestore.
- Sign in with Google or an email address and password. Email/password accounts do not require a verification code.
- Block a curated set of known disposable email domains during email/password sign-in and account creation; Firestore also rejects those password-authenticated sessions from synced data.
- Phone number sign-in uses an SMS one-time code and may incur carrier and Firebase charges; it cannot be used while this project stays on the no-billing Spark setup.
- Use a minimal Jetpack Compose interface with light, calm colors.

## How alarms and sync work

The device is the source of truth for whether an alarm can ring: each saved schedule is written locally and scheduled with Android. When a user is signed in, the same schedule is also written to that user's private Firestore collection. Other signed-in devices listen for changes, save them locally, and schedule them on that device.

![Daybreak alarm and sync workflow](docs/images/workflow.svg)

When an alarm fires, Android starts a receiver and foreground audio service. The service plays the selected tone and posts a high-priority notification; Android can also show Daybreak's ringing screen over the lock screen when permission and system settings allow it. Snooze schedules a new local alarm, while Stop cancels the active ring.

## Architecture

Daybreak keeps the UI, alarm rules, local persistence, and Firebase access in small Kotlin modules. The app does not use a custom server: Firebase Authentication identifies the account, and Firestore rules scope every alarm document to its owner's UID.

![Daybreak Android architecture](docs/images/architecture.svg)

```text
app/src/main/java/com/daybreak/alarm/
├── alarms/       AlarmManager scheduling and broadcast receivers
├── data/          Local store and Firebase-backed repository
├── model/         Alarm schedule and next-occurrence logic
├── ringing/       Lock-screen activity and foreground audio service
└── ui/            Compose screens and theme
```

## Build and run

### Requirements

- Android Studio with JDK 17
- Android SDK 36
- Android 8.0 (API 26) or newer

Open the project in Android Studio and run the `app` configuration on an Android device or emulator. To build a debug APK and run the alarm schedule unit tests from PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Firebase setup and device sync

The Firebase project is `daybreak-alarm-20261121`. It uses the Standard Cloud Firestore database in Sydney (`australia-southeast1`) on the Spark plan, with no billing account attached. Firestore security rules are in `firestore.rules` and restrict alarm data to the authenticated owner's UID.

Google and email/password sign-in are enabled for Firebase Authentication. The OAuth app is named **Daybreak Alarm**, with **marufmorshed35@gmail.com** as its support contact. The Android app's debug signing fingerprint is registered with Firebase, and the local debug build includes its Google OAuth client configuration. Email/password login does not send a verification code; account creation requires an eight-character minimum password in Daybreak.

Phone sign-in is implemented in the Android client, but Firebase requires a linked Cloud Billing account to use its SMS service, and SMS is billed per message. To keep this personal project on the no-cost Spark plan, billing has not been linked and the Firebase Phone provider has not been activated. If enabled later, use an SMS region policy that allows only intended countries and monitor SMS usage to reduce abuse.

To prepare another local build for Firebase:

1. Fetch the Android configuration file:

   ```powershell
   npx -y firebase-tools@latest apps:sdkconfig ANDROID 1:257584932071:android:8f266236fa08325ab3ee42 --out app/google-services.json --project daybreak-alarm-20261121
   ```

2. If you sign a release build with a different key, register that key's SHA-1 fingerprint in Firebase project settings.
3. Install the app on each phone and sign in with the same Google account or email/password account.

`app/google-services.json` is intentionally ignored by Git. The app can still run in local-only mode without it. Firestore's Android SDK queues supported writes while offline. Devices catch up from the remote listener when online; alarms already scheduled on a device continue to ring locally.

## Security and privacy

- Firestore rules deny access outside `users/{uid}/alarms/{alarmId}` and require the request's authenticated UID to match the document owner.
- Firebase Authentication manages credentials; passwords are never stored by Daybreak. Sign-in failures use a generic message to avoid exposing account lookup details. Email/password login skips email ownership verification by design, so an address typo can prevent account recovery.
- Disposable-email blocking uses a maintained-in-code denylist of known domains, including Temp-Mail. Disposable services change domains frequently, so the list is not an exhaustive guarantee; Firebase Auth itself does not block temporary email services at account creation on this no-cost setup.
- Alarm fields and values are validated in `firestore.rules`; the Android client also validates remote records before scheduling them.
- `google-services.json`, signing keys, local Gradle properties, build output, and local SDK paths are excluded from Git.
- Android backup and device-transfer backup are disabled for alarm data.
- Firebase remains on the Spark plan with no billing account attached. Free quotas have limits; usage beyond those limits can require a billing plan.
- Phone authentication sends SMS and requires a billing account; it remains inactive until the owner chooses to enable billing and the Phone provider.
- Exact alarms, notifications, and lock-screen presentation depend on Android permissions and device power settings. Force-stopping the app prevents broadcasts until Android allows it to run again.

## Project status

Daybreak is a small, free personal project. It currently targets Android; a desktop companion can be considered later. No release APK or license has been published.

## License

No license has been added. All rights are reserved by the project owner.
