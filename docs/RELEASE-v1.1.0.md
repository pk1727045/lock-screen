## ZenLock v1.1.0

Install the attached **ZenLock-v1.1.0-release-signed.apk** directly (not a source
archive or debug build). Compare its SHA-256 with the attached `SHA256SUMS`.
`verification-output.txt` contains the actual build/test/signature/permission
verification output for this exact release APK.

### New
- **Call Anyone:** local lock-screen keypad or system Phone app for Contacts /
  Recents, using ACTION_DIAL only. No contacts, call-phone or phone-read permission.
- Service-acknowledged **45-second grace before keyguard dismissal**, call/ringing/
  communication suppression, and **5-second post-call buffer** on Android 12+.
- **After-Timer Tasks:** local bullet points, add-only while Locked, Add/keyboard
  Done, no mutation controls during a session. Completion retains tasks; Complete
  and Home allow check/remove/Clear All but never adding.
- Keyboard-aware scrolling/IME padding and adjustResize above keyguard.
- Version code 2, version name 1.1.0; expanded JVM policy and JSON persistence tests.

### Privacy and platform notes
The final APK is checked against the same six-permission allowlist. No Internet,
contacts, telephony-read, call-phone, overlay, accessibility or wake-lock
permission. Android may require your device credential to open Phone; ZenLock
never bypasses it or automatically places a call. API 26–30 call-end detection
is limited to OS screen/unlock/grace events; Android 12+ has the mode listener.
Device Admin is required and remains bypassable through OS controls such as
force-stop, safe mode or admin revocation. Physical-device tests are not claimed.

### Signing / upgrades
If persistent repository signing secrets are configured, the workflow uses them.
Otherwise it generates a private release key, never an unsigned or debug APK.
**Independent auto-key CI builds cannot update one another.** If Android reports
a signature conflict with v1.0.0 or a branch artifact, wait for any active session
to end, deactivate ZenLock's Device Administrator, then uninstall the old app
before installing this release. Uninstalling erases local tasks/settings/schedules:
record anything you need first. Persistent signing secrets are needed for future
in-place upgrades. Private signing keys are not attached to releases.
