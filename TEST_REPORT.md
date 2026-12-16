# ZenLock v1.1.0 verification

## Build status

Local environment has no JDK/Android SDK. Actual Android compilation, JVM tests,
release lint, R8, merged manifest audit and final APK audits run in GitHub Actions.
Final run/release results will be recorded after verification. No physical-device
or emulator tests have been performed; no such results are claimed.

## Automated coverage

The original eight domain tests remain. New JVM tests cover grace activation
only during Locked sessions with remaining time, exact 45-second expiry,
ringing/in-call/communication suppression, 5-second post-call buffer (even if
original grace was not used up), long calls, subsequent calls during the buffer,
admin revocation/session expiry, task add-only Locked rules, whitespace/duplicate
rejection, prohibition of check/remove/clear during Locked/Locking, management
only outside a running session, task retention at completion and JSON round-trip
reload with the exact production codec (including v1.0.0 compatibility).

## Required physical-device checklist — NOT RUN

- Install signed v1.1.0, check versionCode 2/versionName 1.1.0 and six permissions.
- Start a one-minute session, wake screen, use **Call Anyone** and enter digits,
  +, *, #, backspace/clear without unlocking; no system keyboard should be needed.
- Dial typed number: Android credential prompt appears if keyguard is secure;
  after success, correct number appears in Phone app without being auto-called.
- Cancel/fail keyguard dismissal: no Phone app launch, no placed call, visible
  error, re-lock resumes at grace expiry. Test >45 seconds at credential prompt.
- Open Phone App (Contacts / Recents): choose contact/recent in the system app;
  ZenLock requests no contacts, phone-read, or call permission.
- Unlock during 45-second grace: no immediate USER_PRESENT re-lock. Without a
  call, device re-locks at expiry if the timer is still running.
- Incoming ringing call, answered call, and communication-mode VoIP: never
  re-lock during the call, even beyond 45 seconds. After hang-up, allow 5 seconds,
  then re-lock. Repeat with another call during the 5-second buffer.
- If timer ends during grace/call/buffer, never re-lock afterward. Completed Call
  Anyone must not activate grace or start the service. Android's emergency
  dialer always stays available; do not place test calls to emergency services.
- While Locked, add trimmed tasks using Add and keyboard Done; ignore blank
  input. Confirm bullet list only: no check, edit, remove, or Clear All controls.
- Test 200% fonts, small screen, keyboard open and landscape: adjustResize and
  Compose IME padding/scrolling keep task input and list reachable over keyguard.
- At zero input disappears; tasks persist. Complete and Home screens allow
  check/remove/Clear All but never adding. Home card appears only if nonempty.
- Screen off/on, process recreation, reboot: task bullets and done status remain.
  Verify old local tasks survive migration when installed with matching key.
- Repeat original admin, early unlock, Doze/exact alarm, timezone/reboot,
  notification dismissal, denied-notification, and uninstall checks from
  `docs/TEST_REPORT-v1.0.0.md`.

Android 12+ audio-mode listener drives immediate call-end detection. API 26–30
has no OnModeChangedListener: call safety is re-evaluated on screen/unlock/grace
callbacks; precise end detection is OS-limited on these older releases. Neither
ordinary Device Admin nor OEM background behavior is bypass-proof. No network,
telephony or accessibility permission is added to work around these limits.
