# ZenLock verification report

## Local environment

The Arena checkout has no JDK (`java: command not found`) and no Android SDK
(`ANDROID_HOME` and `ANDROID_SDK_ROOT` unset). Therefore this is the specification's
**Case B**, not a claim of a locally compiled APK. GitHub authentication and
branch pushes work. Android verification was executed successfully by the
committed GitHub Actions workflow on JDK 17 with Android SDK 35/build-tools 35.0.0.

Only a green workflow with the final-binary signature/permission checks counts
as a verified release. Source review alone is not sufficient. No physical
Android device or emulator results have been obtained in this workspace.

## Verified release — PASS

- Source commit: `68a3523e19e8860dc9ff15aa17e02efbb0e6e130`.
- Green workflow: https://github.com/pk1727045/lock-screen/actions/runs/49701206376
- **Download signed APK artifact ZIP:** https://github.com/pk1727045/lock-screen/actions/runs/49701206376/artifacts/16954493161
- Inside the ZIP: `ZenLock-v1.0.0-release-signed.apk`, `SHA256SUMS`, and the complete
  unedited `verification-output.txt`. Extract the APK and install it directly.
- Artifact expiry reported by GitHub: 2027-03-16 (download before then).
- APK size: **1,044,713 bytes** (1.045 MB decimal; comfortably under 8 MB).
- APK SHA-256: `1470b7b6b917743c1212c42c18d45765cc59d794686651dab3690abbaedb0e1f`.
- Automated tests: **8 run, 0 skipped, 0 failures, 0 errors**.
- `lintRelease`, `verifyReleaseManifest`, R8/resource shrinking and `assembleRelease`: **PASS**.
- `apksigner verify`: **PASS**, v2 **true**, v3 **true**, RSA 2048-bit signer.
- Final `aapt2` audit: **only the six allowlisted permissions**, min SDK 26,
  target SDK 35, no `application-debuggable` flag.
- Final-binary signature/permission/metadata/size Python audit: **PASS**.
- Physical-device/emulator tests: **NOT RUN**. This is not an Android 12–16
  device-certification or a claim of tamper-proof enforcement.

The checkout's network policy cannot reach GitHub's Azure artifact-storage host,
so `gh run download` could not copy the APK into local `dist/`. The green CI
artifact above is the delivered binary under Case B. Do not mistake the
artifact ZIP's digest/size for the APK's digest/size listed above.

CI used an automatically generated private release key (not the debug key).
The key is not published. Configure persistent signing secrets for future
upgrade-compatible builds; otherwise independently built APKs require uninstall
and reinstall. The release APK itself is directly installable as-is.

Earlier runs exposed SDK PATH setup, an ambiguous lifecycle import, and the
`minSdkVersion` vs `sdkVersion` aapt2 output spelling. Those failures were fixed;
the linked final run passed every gate. No failure output is presented as a
successful result.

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

## Exact, unedited final CI command output

The following is the complete evidence published by the final run, including
Gradle output, signature/certificate details, final APK permission/badging output,
size, checksum and JUnit XML. It has not been rewritten or summarized.

```text
+ ./scripts/ensure_keystore.sh
Generating 2,048 bit RSA key pair and self-signed certificate (SHA256withRSA) with a validity of 10,000 days
	for: CN=ZenLock Local Release, O=ZenLock, C=IN
Generated private local release key. Back up key + properties securely; never commit them.
+ ./gradlew --console=plain testDebugUnitTest lintRelease verifyReleaseManifest assembleRelease
Using local release signing configuration.
Downloading https://services.gradle.org/distributions/gradle-8.9-bin.zip
............10%.............20%.............30%.............40%.............50%.............60%.............70%.............80%.............90%.............100%

Welcome to Gradle 8.9!

Here are the highlights of this release:
 - Enhanced Error and Warning Messages
 - IDE Integration Improvements
 - Daemon JVM Information

For more details see https://docs.gradle.org/8.9/release-notes.html

Starting a Gradle Daemon (subsequent builds will be faster)
> Task :app:checkKotlinGradlePluginConfigurationErrors SKIPPED
> Task :app:preBuild UP-TO-DATE
> Task :app:preDebugBuild UP-TO-DATE
> Task :app:generateDebugResValues
> Task :app:checkDebugAarMetadata
> Task :app:mapDebugSourceSetPaths
> Task :app:generateDebugResources
> Task :app:packageDebugResources
> Task :app:mergeDebugResources
> Task :app:createDebugCompatibleScreenManifests
> Task :app:extractDeepLinksDebug
> Task :app:parseDebugLocalResources

> Task :app:processDebugMainManifest
/home/runner/work/lock-screen/lock-screen/app/src/main/AndroidManifest.xml:8:5-88 Warning:
	uses-permission#android.permission.WAKE_LOCK was tagged at AndroidManifest.xml:8 to remove other declarations but no other declaration present

> Task :app:processDebugManifest
> Task :app:processDebugManifestForPackage
> Task :app:javaPreCompileDebug
> Task :app:preDebugUnitTestBuild UP-TO-DATE
> Task :app:javaPreCompileDebugUnitTest
> Task :app:buildKotlinToolingMetadata
> Task :app:preReleaseBuild UP-TO-DATE
> Task :app:checkReleaseAarMetadata
> Task :app:generateReleaseResValues
> Task :app:mapReleaseSourceSetPaths
> Task :app:generateReleaseResources
> Task :app:processDebugResources
> Task :app:mergeReleaseResources
> Task :app:packageReleaseResources
> Task :app:createReleaseCompatibleScreenManifests
> Task :app:parseReleaseLocalResources
> Task :app:extractDeepLinksRelease

> Task :app:processReleaseMainManifest
/home/runner/work/lock-screen/lock-screen/app/src/main/AndroidManifest.xml:8:5-88 Warning:
	uses-permission#android.permission.WAKE_LOCK was tagged at AndroidManifest.xml:8 to remove other declarations but no other declaration present

> Task :app:processReleaseManifest
> Task :app:processReleaseManifestForPackage
> Task :app:javaPreCompileRelease
> Task :app:extractProguardFiles
> Task :app:preReleaseUnitTestBuild UP-TO-DATE

> Task :app:verifyReleaseManifest
Release manifest permission allowlist PASS: [android.permission.POST_NOTIFICATIONS, android.permission.FOREGROUND_SERVICE, android.permission.FOREGROUND_SERVICE_SPECIAL_USE, android.permission.RECEIVE_BOOT_COMPLETED, android.permission.SCHEDULE_EXACT_ALARM, android.permission.VIBRATE]; non-debuggable PASS

> Task :app:mergeReleaseJniLibFolders
> Task :app:processReleaseResources
> Task :app:mergeReleaseNativeLibs

> Task :app:stripReleaseDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so.

> Task :app:extractReleaseNativeSymbolTables
> Task :app:checkReleaseDuplicateClasses
> Task :app:mergeReleaseNativeDebugMetadata NO-SOURCE
> Task :app:mergeReleaseStartupProfile
> Task :app:mergeReleaseArtProfile
> Task :app:mergeReleaseShaders
> Task :app:compileReleaseShaders NO-SOURCE
> Task :app:generateReleaseAssets UP-TO-DATE
> Task :app:mergeReleaseAssets
> Task :app:compressReleaseAssets
> Task :app:extractReleaseVersionControlInfo
> Task :app:collectReleaseDependencies
> Task :app:convertLinkedResourcesToProtoRelease
> Task :app:sdkReleaseDependencyData
> Task :app:validateSigningRelease
> Task :app:writeReleaseAppMetadata
> Task :app:writeReleaseSigningConfigVersions
> Task :app:compileDebugKotlin
> Task :app:compileReleaseKotlin
> Task :app:compileDebugJavaWithJavac NO-SOURCE
> Task :app:bundleDebugClassesToRuntimeJar
> Task :app:bundleDebugClassesToCompileJar
> Task :app:processDebugJavaRes
> Task :app:compileReleaseJavaWithJavac NO-SOURCE
> Task :app:compileDebugUnitTestKotlin
> Task :app:generateReleaseLintReportModel
> Task :app:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :app:processDebugUnitTestJavaRes
> Task :app:testDebugUnitTest
> Task :app:bundleReleaseClassesToCompileJar
> Task :app:generateReleaseUnitTestLintModel
> Task :app:generateReleaseLintVitalReportModel
> Task :app:expandReleaseArtProfileWildcards
> Task :app:mergeReleaseGeneratedProguardFiles
> Task :app:processReleaseJavaRes
> Task :app:mergeReleaseJavaResource
> Task :app:lintAnalyzeReleaseUnitTest
> Task :app:lintVitalAnalyzeRelease
> Task :app:lintVitalReportRelease SKIPPED
> Task :app:lintVitalRelease SKIPPED
> Task :app:lintAnalyzeRelease
> Task :app:minifyReleaseWithR8

> Task :app:lintReportRelease
Wrote HTML report to file:///home/runner/work/lock-screen/lock-screen/app/build/reports/lint-results-release.html

> Task :app:lintRelease
> Task :app:compileReleaseArtProfile
> Task :app:shrinkReleaseRes
> Task :app:convertShrunkResourcesToBinaryRelease
> Task :app:optimizeReleaseResources
> Task :app:packageRelease
> Task :app:createReleaseApkListingFileRedirect
> Task :app:assembleRelease
gradle/actions: Writing build results to /home/runner/work/_temp/.gradle-actions/build-results/__run_3-1797387877218.json

BUILD SUCCESSFUL in 2m 38s
77 actionable tasks: 77 executed
+ cp app/build/outputs/apk/release/app-release.apk ./dist/ZenLock-v1.0.0-release-signed.apk
+ /usr/local/lib/android/sdk/build-tools/35.0.0/apksigner verify --verbose --print-certs ./dist/ZenLock-v1.0.0-release-signed.apk
Verifies
Verified using v1 scheme (JAR signing): false
Verified using v2 scheme (APK Signature Scheme v2): true
Verified using v3 scheme (APK Signature Scheme v3): true
Verified using v3.1 scheme (APK Signature Scheme v3.1): false
Verified using v4 scheme (APK Signature Scheme v4): false
Verified for SourceStamp: false
Number of signers: 1
Signer #1 certificate DN: CN=ZenLock Local Release, O=ZenLock, C=IN
Signer #1 certificate SHA-256 digest: a2f3e3cdb2520b99d1fc1c4566b6b0c4561dce635ea2618c329cb73a3ee43b97
Signer #1 certificate SHA-1 digest: fc4ab5f1b5ecaed87c4488cdb0909b84a1dd0a12
Signer #1 certificate MD5 digest: fec363601d8db44decf9aa24941bcc7b
Signer #1 key algorithm: RSA
Signer #1 key size (bits): 2048
Signer #1 public key SHA-256 digest: 261d7d461515496d8cf7ec6418cf898d22aaa8593d66e50974eedd68fa4e9d97
Signer #1 public key SHA-1 digest: f3b87d274776f893b995d2bd4e10c7be58be2d1d
Signer #1 public key MD5 digest: 4e2e13293c63678136e16f2c2f748459
+ /usr/local/lib/android/sdk/build-tools/35.0.0/aapt2 dump permissions ./dist/ZenLock-v1.0.0-release-signed.apk
package: com.zenlock
uses-permission: name='android.permission.POST_NOTIFICATIONS'
uses-permission: name='android.permission.FOREGROUND_SERVICE'
uses-permission: name='android.permission.FOREGROUND_SERVICE_SPECIAL_USE'
uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
uses-permission: name='android.permission.SCHEDULE_EXACT_ALARM'
uses-permission: name='android.permission.VIBRATE'
+ /usr/local/lib/android/sdk/build-tools/35.0.0/aapt2 dump badging ./dist/ZenLock-v1.0.0-release-signed.apk
+ head -n 30
package: name='com.zenlock' versionCode='1' versionName='1.0.0' platformBuildVersionName='15' platformBuildVersionCode='35' compileSdkVersion='35' compileSdkVersionCodename='15'
minSdkVersion:'26'
targetSdkVersion:'35'
uses-permission: name='android.permission.POST_NOTIFICATIONS'
uses-permission: name='android.permission.FOREGROUND_SERVICE'
uses-permission: name='android.permission.FOREGROUND_SERVICE_SPECIAL_USE'
uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
uses-permission: name='android.permission.SCHEDULE_EXACT_ALARM'
uses-permission: name='android.permission.VIBRATE'
application-label:'ZenLock'
application-icon-160:'res/wd.xml'
application: label='ZenLock' icon='res/wd.xml'
launchable-activity: name='com.zenlock.ui.MainActivity'  label='' icon=''
property: name='android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE' value='Enforces active digital detox lock timer and displays ongoing countdown notification' 
feature-group: label=''
  uses-feature: name='android.hardware.faketouch'
  uses-implied-feature: name='android.hardware.faketouch' reason='default feature for all apps'
provides-component:'device-admin'
main
other-activities
other-receivers
other-services
supports-screens: 'small' 'normal' 'large' 'xlarge'
supports-any-density: 'true'
locales: '--_--'
densities: '160'
native-code: 'arm64-v8a' 'armeabi-v7a' 'x86' 'x86_64'
+ stat '--printf=APK size: %s bytes\n' ./dist/ZenLock-v1.0.0-release-signed.apk
APK size: 1044713 bytes
+ sha256sum ./dist/ZenLock-v1.0.0-release-signed.apk
+ tee dist/SHA256SUMS
1470b7b6b917743c1212c42c18d45765cc59d794686651dab3690abbaedb0e1f  ./dist/ZenLock-v1.0.0-release-signed.apk
+ python3 scripts/verify_apk.py ./dist/ZenLock-v1.0.0-release-signed.apk /usr/local/lib/android/sdk/build-tools/35.0.0/aapt2 /usr/local/lib/android/sdk/build-tools/35.0.0/apksigner
Final APK allowlist, release metadata, v2/v3 signatures and <8 MB budget: PASS (1044713 bytes)
+ cat app/build/test-results/testDebugUnitTest/TEST-com.zenlock.domain.FocusTest.xml
<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.zenlock.domain.FocusTest" tests="8" skipped="0" failures="0" errors="0" timestamp="2026-12-16T02:26:00" hostname="runnervm5g69j" time="0.098">
  <properties/>
  <testcase name="wallClockTamperingCannotShortenSameBoot" classname="com.zenlock.domain.FocusTest" time="0.006"/>
  <testcase name="rebootRecoveryAndClamp" classname="com.zenlock.domain.FocusTest" time="0.0"/>
  <testcase name="stateTransitionsAndDoubleLockGuard" classname="com.zenlock.domain.FocusTest" time="0.001"/>
  <testcase name="durationParsingAndMultiDayFormatting" classname="com.zenlock.domain.FocusTest" time="0.041"/>
  <testcase name="selectedWeekdayRecurrenceAndNoDuplicateAtExactTime" classname="com.zenlock.domain.FocusTest" time="0.031"/>
  <testcase name="scheduleOverlapLaterEndWins" classname="com.zenlock.domain.FocusTest" time="0.003"/>
  <testcase name="springGapShiftsForwardAndFallFoldRunsOnce" classname="com.zenlock.domain.FocusTest" time="0.013"/>
  <testcase name="invalidSchedulesRejected" classname="com.zenlock.domain.FocusTest" time="0.002"/>
  <system-out><![CDATA[]]></system-out>
  <system-err><![CDATA[]]></system-err>
</testsuite>

```
