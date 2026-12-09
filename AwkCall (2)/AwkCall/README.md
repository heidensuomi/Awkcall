# AwkCall

an app to use whenever you are stuck somewhere awkward lol

Schedule a fake incoming call (1 to 30 seconds). Everything is simulated on the device. Nothing dials, nothing contacts a number.

Package `com.awkcall.hei.app` · Kotlin · Jetpack Compose · Material 3 · MVVM · DataStore · min Android 10 (API 29), compile/target SDK 35.

## Status

Written but **not compiled or run yet**. It was produced in an environment with no Android SDK and no network, so there are no APKs in this zip and nothing below has been tested on a device. Expect a first build to need a small fix or two. Android 16/17 behaviour is unverified; the app targets SDK 35.

## Build

**GitHub Actions (no local setup).** Push this folder to a GitHub repo on `main`. `.github/workflows/build.yml` runs the unit tests and builds `app-debug.apk` and `app-release.apk`, uploaded as the `awkcall-apks` artifact. You can also run it from the Actions tab (workflow_dispatch).

**Android Studio.** Open the folder, let it sync (it downloads Gradle 8.9 from `gradle/wrapper/gradle-wrapper.properties`), then Build > Build APK(s). The wrapper jar and `gradlew` scripts aren't included; run `gradle wrapper` once if you want them.

**Command line** (JDK 17, Android SDK 35, Gradle 8.9): `gradle assembleDebug assembleRelease`

Output: `app/build/outputs/apk/debug/app-debug.apk` and `.../release/app-release.apk`.

There is no native code, so each APK is already universal and runs on armeabi-v7a, arm64-v8a, x86 and x86_64.

## Release signing

Without a keystore the release APK is signed with the debug key so it installs. For a real signing key, set these before building (as repo secrets in CI):

`AWKCALL_KEYSTORE` (path), `AWKCALL_KEYSTORE_PASSWORD`, `AWKCALL_KEY_ALIAS`, `AWKCALL_KEY_PASSWORD`

Release minification is off and release lint is skipped until the project has been built once.

## Install

`adb install -r app-debug.apk`, or copy the APK to the phone and open it (allow installs from that source).

## How it works

- Schedule Call stores the trigger time in DataStore and arms one `AlarmManager` alarm (`setExactAndAllowWhileIdle`). If exact alarms aren't allowed (Android 12+ can deny them), it falls back to an inexact idle-friendly alarm and the Actions screen says so, with a shortcut to the setting.
- When it fires, `CallEngine` starts the ringtone and vibration, and a short-lived foreground service posts a call-style notification with a full-screen intent. If AwkCall is open, the call screen opens directly.
- Answer / decline / end all stop the ringtone and vibration. Unanswered calls stop after 45 seconds. The optional auto-end timer starts when you answer.
- No reboot receiver: a countdown is 30 seconds at most, so a stale one is simply cleared.
- Sound and vibration respect the ringer switch, Do Not Disturb and audio focus. If the phone is silent or in DND the call may be silent; the app says so instead of promising sound.
- Widget: tap starts the call using the shortcut countdown, without opening the app. Turn Quick activation off in Settings to disable it.
- Volume shortcut: opt-in. Android only gives key presses to apps through an accessibility service, so you have to switch AwkCall on in Accessibility settings yourself. On Android 13+ a sideloaded app also needs "Allow restricted settings" in App info first. Hold both volume buttons for about a second. It is likely to work with the screen on and not with it off. The service reads no screen content and never consumes key presses. I haven't confirmed that Android accepts a key-filter service declared without event types on every device.

## Permissions

VIBRATE, POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, USE_FULL_SCREEN_INTENT, FOREGROUND_SERVICE (+ media playback type), WAKE_LOCK (held only while ringing). No contacts, SMS, call log, microphone, location or phone permissions.

## Test checklist

Run on at least one Android 10-11 device and one Android 13+ device.

1. Countdown at 1, 10 and 30 seconds fires on time.
2. Cancel mid-countdown: Actions screen resets, nothing rings afterwards.
3. Press Schedule twice quickly: only one call.
4. Leave the app / switch apps / screen off, then wait: call arrives.
5. Locked screen: call screen shows (Android 14+: allow full-screen calls first).
6. Answer: sound and vibration stop, timer counts. End call returns you out.
7. Decline: sound and vibration stop immediately.
8. Auto-end at 15 s: call ends cleanly after answering.
9. Ringtone select, preview, volume; ringtone off; vibration off; each pattern; strength (only shown if the hardware supports it).
10. Settings survive force-stop and reopen.
11. Widget: add, tap with the app closed, call arrives. Tap again while scheduled: "already scheduled".
12. Volume shortcut: enable, follow the Accessibility steps, hold both buttons.
13. Predictive back: Android 13 needs "Predictive back animations" in developer options; 14+ has it on. Swipe back from Settings and Author, cancel halfway, then commit. Swipe back from Actions for the system back-to-home animation.
14. Deny the notification permission: call still schedules, hint appears on Actions.
15. DND on / silent mode: no sound, hint shown.

Unit tests (`gradle testDebugUnitTest`) only cover the small formatting helpers.

The handset glyph is the Material Icons "call" path (Apache 2.0).
