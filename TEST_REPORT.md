# ZenLock verification report

## Local environment

The Arena checkout has no JDK (`java: command not found`) and no Android SDK
(`ANDROID_HOME` and `ANDROID_SDK_ROOT` unset). Therefore this is the specification's
**Case B**, not a claim of a locally compiled APK. GitHub authentication and
branch pushes work. Android verification is being executed by the committed
GitHub Actions workflow; final run details will be recorded here after it ends.

Only a green workflow with the final-binary signature/permission checks counts
as a verified release. Source review alone is not sufficient. No physical
Android device or emulator results have been obtained in this workspace.

## Automated coverage

Eight JVM test methods cover:

1. Valid/invalid and overflow-safe duration parsing, limits, multi-day display.
2. Idle → Locking → Locked → Completed/Error, idempotent begin/double-lock guard.
3. Boot-count changes, remaining-time clamp and expired-session recovery.
4. Same-boot wall-clock tamper resistance using elapsed deadlines.
5. Overlap: retain later end only.
6. Selected weekdays and strict-after recurrence (no duplicate same instant).
7. US DST spring gap and autumn fold (single earlier-offset occurrence).
8. Invalid schedule inputs.

Release gates: `testDebugUnitTest`, `lintRelease`, `verifyReleaseManifest`,
`assembleRelease`, `apksigner verify --verbose --print-certs`, `aapt2 dump
permissions`, `aapt2 dump badging`, final-binary Python allowlist/metadata/v2/v3/
size checks, and SHA-256. Raw CI command outputs are included with the signed
APK artifact as `verification-output.txt` rather than rewritten test results.

## Physical-device checklist — NOT YET RUN

Use a spare/test phone first. Verify on representative Android 12, 13, 14, 15,
and 16 devices, including a restrictive OEM. Use a 1-minute session initially.

- [ ] Install the signed release APK (not debug); compare checksum first.
- [ ] Skip onboarding: Home remains usable without notifications/exact alarms.
- [ ] Activate administrator; inspect that **only lock screen** is requested.
- [ ] Deny notifications. Start a lock: screen blanks immediately, no fake black
      Activity, no permission gate. Home indicates notification is hidden.
- [ ] Try double-tapping Lock Device; confirm one session/FGS/notification only.
- [ ] Wake screen: countdown can show above keyguard without waking the device
      by itself. Try PIN/biometric unlock before zero; device promptly re-locks.
- [ ] No PIN/credential is bypassed when zero is reached. Notification and FGS
      disappear; countdown shows completion when opened/visible.
- [ ] Try 200% font scale, TalkBack navigation, light/dark/system themes. Ensure
      every control remains reachable and seconds aren't repeatedly announced.
- [ ] Add/check/delete tasks, force normal process recreation, reopen: retained.
- [ ] Open **Call** and place a non-emergency test call. Grace lasts 30 seconds;
      no re-lock during ringtone/in-call/communication. On hang-up on Android
      12+, enforcement resumes if time remains. Test grace expiry with no call.
- [ ] Receive a test incoming call while locked; answer/hang up. Confirm audio
      is uninterrupted, keyguard emergency controls remain available. **Do not
      place test calls to emergency services.**
- [ ] Android 14+: allow notifications, swipe the ongoing notification when
      the OS permits it; confirm deleteIntent re-posts while active. Try channel
      disable/enable separately and verify the inline warning.
- [ ] Add/edit/toggle/delete daily and selected-weekday schedules. First save
      requests exact alarms once. Verify no onboarding alarm prompt.
- [ ] Exact alarm allowed: locked/screen-off/Doze scheduled start, no background
      Activity launch; open countdown through notification. Later overlapping
      end extends; earlier overlapping end does not shorten.
- [ ] Exact alarm denied: notice shown, inexact schedule attempts are safe;
      blocked FGS start produces attention notification if permission allows
      and Home error otherwise. Deadline cleanup may be delayed in Doze.
- [ ] While locked change wall clock forward/backward (using test tooling):
      same-boot remaining time must not shorten. Change timezone: label and
      future schedules update, no duplicate alarms. Test DST gap/fold zones.
- [ ] Reboot during a session. Unlock credential once if needed to deliver
      BOOT_COMPLETED. Remaining time recovers with documented wall/snapshot
      clamp, service restarts and device re-locks if not expired.
- [ ] Reboot with an expired session: no spurious active FGS; schedules restored.
- [ ] After completion, use the confirmed Deactivate Device Admin shortcut and
      uninstall successfully. During session, in-app deactivation is disabled.
- [ ] Test/record force-stop, OS Stop-app, safe mode, admin revocation, OEM
      killing limitations. Never represent these paths as bypass-proof.
- [ ] Review Android app permissions and final aapt2 evidence: no network,
      telephony-read, overlays, accessibility, storage, or wake-lock permission.
