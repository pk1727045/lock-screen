# ZenLock 1.1.0

A small, offline Android focus lock. Kotlin 2.0.21, Material 3 Compose, Android
26+, compile/target SDK 35, Java 17. No ads, accounts, analytics, paywalls, network
libraries, accessibility service, overlays, or hidden power APIs.

## Install and use

[Download the signed release APK](https://github.com/pk1727045/lock-screen/releases/download/v1.1.0/ZenLock-v1.1.0-release-signed.apk)
as **ZenLock-v1.1.0-release-signed.apk**. [Release and verification assets](https://github.com/pk1727045/lock-screen/releases/tag/v1.1.0). Compare its SHA-256 with the included
`SHA256SUMS`. Allow installation from your file manager, install, and enable
**Device Administrator** in onboarding or Home. Choose a duration and tap
**Lock Device**. The screen is genuinely locked and blanked with
`DevicePolicyManager.lockNow()`, not a black Activity. Choose a secure screen
credential in Android Settings for meaningful keyguard protection.

Notifications are optional. Exact alarms are requested only after creating a
schedule, not during onboarding. Custom durations accept 1 minute through 30
days (720 hours total). No daily cap. Schedule overlap extends only to the later
end. Schedules use local time: DST gaps shift forward; folds run once at the
earlier offset. There is no catch-up for missed occurrences while the device
was powered off.

## Privacy and permissions

The final binary is audited against this complete uses-permission allowlist:

| Permission | Purpose |
|---|---|
| POST_NOTIFICATIONS | Optional countdown/status notification on Android 13+ |
| FOREGROUND_SERVICE | Keep an active session enforcement service |
| FOREGROUND_SERVICE_SPECIAL_USE | Android 14+ focus-session service type |
| RECEIVE_BOOT_COMPLETED | Restore sessions and schedules after reboot |
| SCHEDULE_EXACT_ALARM | Optional precise scheduled locks and deadline cleanup |
| VIBRATE | Optional subtle haptic feedback |

The administrator receiver is protected by `BIND_DEVICE_ADMIN`; this is a
receiver **binding permission**, not an app-requested permission. Its policy XML
contains **only force-lock**. No INTERNET, network state, Wi-Fi, wake lock,
contacts, phone, SMS, camera, audio recording, location, storage, usage stats,
advertising ID, overlay, or accessibility permissions. Calls use `ACTION_DIAL`
without reading phone data or placing calls directly. `AudioManager.mode`
suspends enforcement during ringtone/call/communication modes. The dialer has a
bounded 45-second grace window. Communication audio from other apps can also
suspend re-locking; this is intentionally conservative for call safety.

Session data, preferences, schedules, and tasks use versioned device-protected
local SharedPreferences/JSON; backup is disabled. These are app-private, but
available before credential unlock: do not store sensitive information in
focus tasks. No runtime network code or cloud backup. Build-time Gradle/CI
needs Internet access to obtain SDKs and dependencies; the app does not.

## Build and sign

Install JDK 17 and Android SDK platform 35/build-tools 35.0.0; set `ANDROID_HOME`.
The pinned Gradle 8.9 wrapper is included (Windows: `gradlew.bat`).

```sh
./scripts/ensure_keystore.sh
./gradlew testDebugUnitTest lintRelease verifyReleaseManifest assembleRelease
mkdir -p dist
cp app/build/outputs/apk/release/app-release.apk dist/ZenLock-v1.1.0-release-signed.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs dist/ZenLock-v1.1.0-release-signed.apk
"$ANDROID_HOME/build-tools/35.0.0/aapt2" dump permissions dist/ZenLock-v1.1.0-release-signed.apk
"$ANDROID_HOME/build-tools/35.0.0/aapt2" dump badging dist/ZenLock-v1.1.0-release-signed.apk | head -n 30
python3 scripts/verify_apk.py dist/ZenLock-v1.1.0-release-signed.apk "$ANDROID_HOME/build-tools/35.0.0/aapt2" "$ANDROID_HOME/build-tools/35.0.0/apksigner"
sha256sum dist/ZenLock-v1.1.0-release-signed.apk
```

Release is non-debuggable, R8-minified/resource-shrunk and v1/v2/v3 signed.
`assembleRelease` depends on a merged-manifest allowlist check; the final APK
check separately validates permissions, min/target SDK, non-debuggable metadata,
v2/v3 signing, and the strict <8,000,000-byte budget.

### Keep your release key persistent

On a clean local build, the wrapper invokes `scripts/ensure_keystore.sh`, which
generates a private random-password RSA-2048 PKCS12 release key valid 10,000 days.
It is **not** the Android debug key. The key, properties, and credentials are
ignored by Git. Back up `zenlock-release.jks` and `keystore.properties` privately:
Android requires the same signing identity for future updates.

To use an existing key, set all four environment variables (absolute file path):
`ZENLOCK_STORE_FILE`, `ZENLOCK_STORE_PASSWORD`, `ZENLOCK_KEY_ALIAS`,
`ZENLOCK_KEY_PASSWORD`; or supply ignored root `keystore.properties`:

```properties
storeFile=../your-persistent-release-key.jks
storePassword=your-private-password
keyAlias=your-release-alias
keyPassword=your-private-key-password
```

Do not commit actual values. A configured key is never silently replaced.
Windows can use the included PowerShell bootstrapper.

CI runs on push and manual dispatch; `v*` tag pushes publish a GitHub Release.
Configure repository secrets `ZENLOCK_KEYSTORE_BASE64`, `ZENLOCK_STORE_PASSWORD`,
`ZENLOCK_KEY_ALIAS`, `ZENLOCK_KEY_PASSWORD` for persistent CI signing. Without
secrets CI generates a fresh release key: **independently built CI APKs cannot
update one another**. Uninstall the old app (which clears its data) or configure
a persistent key before distribution. CI does not publish private signing keys.

## Architecture

* `domain/`: pure Kotlin state machine, bounded duration math, monotonic session
  state/reboot recovery, overlap resolution, `java.time` weekday/DST recurrence.
* `data/`: synchronous device-protected enforcement repository with StateFlow;
  explicit versioned JSON for schedules/tasks. No reflective serialization.
* `platform/`: mockable lock interface, force-lock admin, active-only special-use
  FGS, dynamic screen/user-present enforcement, audio-mode listener, alarms,
  notification reposting, and reboot/time-change receivers.
* `ui/`: lifecycle-aware Compose onboarding, Home, countdown/tasks, recurring
  schedule CRUD, theme/status settings, uninstall shortcut, AndroidViewModel.

No 1 Hz background loop, wake lock, WorkManager, Timer, or Thread.sleep.
Only the STARTED lock-screen UI updates each second. Notification uses the
system countdown chronometer (no app-driven per-second background update).
A deadline handler + alarm do cleanup. The screen-off snapshot is synchronous;
wall-clock labels are recalculated without modifying the monotonic deadline.

## Intentional Android limits — not tamper-proof parental control

* **Ordinary Device Admin cannot make a bypass-proof lock.** Safe mode,
  force-stop, Settings/admin revocation, OS “Stop app” controls, process death,
  aggressive OEM killing, or uninstall by privileged tools can interrupt it.
  This app is not a device owner/kiosk, does not block Settings, and does not
  prevent users exercising OS control. A sticky FGS restart is best-effort.
* Android 12–16 enforcement is designed around official APIs, not physically
  certified on every OEM/version. Enable background activity/autostart and
  exempt ZenLock from OEM battery restrictions if needed. These settings are
  user-controlled, not silently changed by the app.
* The lock Activity shows above keyguard **when it has been opened**. Android
  forbids arbitrary background Activity launches. A schedule locks directly
  without opening a UI; tap the notification to open the countdown. No full
  screen intent/overlay is requested. The app never dismisses keyguard, wakes
  the screen after a lock, or bypasses the credential at session completion.
* Foreground notifications are not an absolute guarantee: Android/OEM user
  controls can hide/stop them. A deleteIntent re-posts while an active session
  remains, where Android delivers deletion. Denial doesn't prevent locking;
  task-manager FGS UI is controlled by Android.
* Without exact-alarm access, Doze can delay schedules **and deadline cleanup**.
  Monotonic remaining time still prevents re-locking beyond zero. An inexact
  background trigger may not have permission to start an FGS: state is rolled
  back and a high-priority attention notification is posted if notifications
  are allowed. Notification denial can hide that fallback; Home retains the
  error. There is no unsafe background Activity-launch workaround.
* Active call/ringtone detection is a permission-free audio-mode heuristic,
  not a telephony API. Android 12+ mode listeners resume enforcement when the
  call ends (after a 5-second buffer); API 26–30 re-evaluate on screen/user-present events and grace
  expiry. OEM call implementations can differ. **Test call safety yourself.**
* Across a reboot there is no trustworthy monotonic clock. Recovery uses
  `clamp(endWall - currentWall, 0, remainingSnapshot)`. Date tampering during
  the same boot cannot shorten a session; reboot + clock manipulation remains
  an inherent weakness without a trusted external clock/device owner.
* Target 35 is built as requested; Android 16 behavior needs physical testing.
  No claim of certified accessibility, measured battery use, or device timing
  benchmarks is made. Layouts scroll for large fonts; timers do not use live
  accessibility announcements or decorative animations.

See [TEST_REPORT.md](TEST_REPORT.md) for actual verification status and the
required physical-device checklist.

## New in v1.1.0

**Call Anyone** opens a local keypad or the system Phone app (Contacts /
Recents). Dialing always uses ACTION_DIAL; no automatic call and no contact
access. Only an active Locked session can grant grace. The service commits
and acknowledges a 45-second grace before requesting keyguard dismissal; the
dialer launches only after successful credential dismissal if locked. Ringing,
call and communication audio suspend enforcement for the full call. On Android
12+, the mode listener resumes enforcement after a 5-second post-call buffer;
without a call the grace expires after 45 seconds. Credentials are never bypassed.

**After-Timer Tasks** are local bullet points. Add only while Locked, via Add
or keyboard Done. While running there is no editing/checking/removal/clear.
After completion tasks survive; Complete and Home allow check/remove/Clear All
but no additions. The data layer rechecks session state on every mutation, not
just UI visibility. The task JSON keys remain compatible with v1.0.0.

The built-in keypad can be used above keyguard; opening Phone still may require
your Android credential. `adjustResize`, scrollable Compose content and IME
padding support typing tasks above keyguard without non-focusable window flags.
