# ZenLock v1.1.0 verification

## Build status

Local environment has no JDK/Android SDK. Actual Android compilation, JVM tests,
release lint, R8, merged manifest audit and final APK audits run in GitHub Actions.
The first v1.1.0 implementation run passed all gates:
https://github.com/pk1727045/lock-screen/actions/runs/49708694676
(21 tests, 0 failures/errors/skips, release lint and R8, v2/v3 signatures,
final permission allowlist and version/size audit). Final revision and tagged
release run results are available from the v1.1.0 Release and attached
`verification-output.txt` / `SHA256SUMS`; signing keys/checksums can differ
between independent CI runs, so use the tagged APK's evidence when installing. No physical-device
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

## Exact initial v1.1.0 branch verification output

This is the unedited output of run 49708694676 at source commit 80d8fd2.
Its checksum belongs only to that branch artifact, not to a later tagged build.
The final release assets contain the verification log/checksum for that binary.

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
> Task :app:createDebugCompatibleScreenManifests
> Task :app:extractDeepLinksDebug
> Task :app:mergeDebugResources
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
> Task :app:javaPreCompileRelease
> Task :app:extractProguardFiles
> Task :app:preReleaseUnitTestBuild UP-TO-DATE

> Task :app:verifyReleaseManifest
Release manifest permission allowlist PASS: [android.permission.POST_NOTIFICATIONS, android.permission.FOREGROUND_SERVICE, android.permission.FOREGROUND_SERVICE_SPECIAL_USE, android.permission.RECEIVE_BOOT_COMPLETED, android.permission.SCHEDULE_EXACT_ALARM, android.permission.VIBRATE]; non-debuggable PASS

> Task :app:mergeReleaseJniLibFolders
> Task :app:mergeReleaseNativeLibs
> Task :app:processReleaseManifestForPackage
> Task :app:checkReleaseDuplicateClasses

> Task :app:stripReleaseDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so.

> Task :app:mergeReleaseArtProfile
> Task :app:mergeReleaseStartupProfile
> Task :app:mergeReleaseShaders
> Task :app:extractReleaseNativeSymbolTables
> Task :app:compileReleaseShaders NO-SOURCE
> Task :app:mergeReleaseNativeDebugMetadata NO-SOURCE
> Task :app:generateReleaseAssets UP-TO-DATE
> Task :app:processReleaseResources
> Task :app:mergeReleaseAssets
> Task :app:compressReleaseAssets
> Task :app:extractReleaseVersionControlInfo
> Task :app:collectReleaseDependencies
> Task :app:convertLinkedResourcesToProtoRelease
> Task :app:sdkReleaseDependencyData
> Task :app:validateSigningRelease
> Task :app:writeReleaseAppMetadata
> Task :app:writeReleaseSigningConfigVersions
> Task :app:compileReleaseKotlin
> Task :app:compileDebugKotlin
> Task :app:compileReleaseJavaWithJavac NO-SOURCE
> Task :app:compileDebugJavaWithJavac NO-SOURCE
> Task :app:processDebugJavaRes
> Task :app:bundleDebugClassesToCompileJar
> Task :app:bundleDebugClassesToRuntimeJar
> Task :app:generateReleaseLintReportModel
> Task :app:bundleReleaseClassesToCompileJar
> Task :app:compileDebugUnitTestKotlin
> Task :app:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :app:processDebugUnitTestJavaRes
> Task :app:testDebugUnitTest
> Task :app:generateReleaseUnitTestLintModel
> Task :app:generateReleaseLintVitalReportModel
> Task :app:expandReleaseArtProfileWildcards
> Task :app:mergeReleaseGeneratedProguardFiles
> Task :app:processReleaseJavaRes
> Task :app:mergeReleaseJavaResource
> Task :app:lintAnalyzeReleaseUnitTest
> Task :app:lintAnalyzeRelease
> Task :app:lintVitalAnalyzeRelease
> Task :app:lintVitalReportRelease SKIPPED
> Task :app:lintVitalRelease SKIPPED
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
gradle/actions: Writing build results to /home/runner/work/_temp/.gradle-actions/build-results/__run_3-1797391051782.json

BUILD SUCCESSFUL in 3m 27s
77 actionable tasks: 77 executed
+ cp app/build/outputs/apk/release/app-release.apk ./dist/ZenLock-v1.1.0-release-signed.apk
+ /usr/local/lib/android/sdk/build-tools/35.0.0/apksigner verify --verbose --print-certs ./dist/ZenLock-v1.1.0-release-signed.apk
Verifies
Verified using v1 scheme (JAR signing): false
Verified using v2 scheme (APK Signature Scheme v2): true
Verified using v3 scheme (APK Signature Scheme v3): true
Verified using v3.1 scheme (APK Signature Scheme v3.1): false
Verified using v4 scheme (APK Signature Scheme v4): false
Verified for SourceStamp: false
Number of signers: 1
Signer #1 certificate DN: CN=ZenLock Local Release, O=ZenLock, C=IN
Signer #1 certificate SHA-256 digest: 2cdfdba014efd3d0017c8d03f9e482a7286335a5dd6e02e966b1a952ca8edd2d
Signer #1 certificate SHA-1 digest: f6962f4ee9e19ae4b916018c084168e8dbe36ee8
Signer #1 certificate MD5 digest: b9084f09d48b05a8f0384f3bac61e092
Signer #1 key algorithm: RSA
Signer #1 key size (bits): 2048
Signer #1 public key SHA-256 digest: a8047d3471b5fcaa2c960780cde675cbcbc70197cb9f100b53614f418bb0b5b5
Signer #1 public key SHA-1 digest: 3e0eb1cb79cad53df37437f0cbc562c0ab65366a
Signer #1 public key MD5 digest: 6f9b71d7366e57dce2fa8a05fad6f141
+ /usr/local/lib/android/sdk/build-tools/35.0.0/aapt2 dump permissions ./dist/ZenLock-v1.1.0-release-signed.apk
package: com.zenlock
uses-permission: name='android.permission.POST_NOTIFICATIONS'
uses-permission: name='android.permission.FOREGROUND_SERVICE'
uses-permission: name='android.permission.FOREGROUND_SERVICE_SPECIAL_USE'
uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
uses-permission: name='android.permission.SCHEDULE_EXACT_ALARM'
uses-permission: name='android.permission.VIBRATE'
+ /usr/local/lib/android/sdk/build-tools/35.0.0/aapt2 dump badging ./dist/ZenLock-v1.1.0-release-signed.apk
+ head -n 30
package: name='com.zenlock' versionCode='2' versionName='1.1.0' platformBuildVersionName='15' platformBuildVersionCode='35' compileSdkVersion='35' compileSdkVersionCodename='15'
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
+ stat '--printf=APK size: %s bytes\n' ./dist/ZenLock-v1.1.0-release-signed.apk
APK size: 1078696 bytes
+ sha256sum ./dist/ZenLock-v1.1.0-release-signed.apk
+ tee dist/SHA256SUMS
3f106ca8dda54754fd04abdb45a974907d081d572f1535637b4a48e3ce6f7303  ./dist/ZenLock-v1.1.0-release-signed.apk
+ python3 scripts/verify_apk.py ./dist/ZenLock-v1.1.0-release-signed.apk /usr/local/lib/android/sdk/build-tools/35.0.0/aapt2 /usr/local/lib/android/sdk/build-tools/35.0.0/apksigner
Final APK allowlist, release metadata, v2/v3 signatures and <8 MB budget: PASS (1078696 bytes)
+ cat app/build/test-results/testDebugUnitTest/TEST-com.zenlock.data.AfterTimerTaskJsonTest.xml app/build/test-results/testDebugUnitTest/TEST-com.zenlock.domain.AfterTimerTasksTest.xml app/build/test-results/testDebugUnitTest/TEST-com.zenlock.domain.CallSafetyTest.xml app/build/test-results/testDebugUnitTest/TEST-com.zenlock.domain.FocusTest.xml
<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.zenlock.data.AfterTimerTaskJsonTest" tests="2" skipped="0" failures="0" errors="0" timestamp="2026-12-16T03:19:20" hostname="runnervm5g69j" time="0.071">
  <properties/>
  <testcase name="legacyVersionOneTasksRemainReadable" classname="com.zenlock.data.AfterTimerTaskJsonTest" time="0.036"/>
  <testcase name="capturedTasksPersistAcrossCompletionAndCodecReload" classname="com.zenlock.data.AfterTimerTaskJsonTest" time="0.034"/>
  <system-out><![CDATA[]]></system-out>
  <system-err><![CDATA[]]></system-err>
</testsuite>
<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.zenlock.domain.AfterTimerTasksTest" tests="5" skipped="0" failures="0" errors="0" timestamp="2026-12-16T03:19:21" hostname="runnervm5g69j" time="0.028">
  <properties/>
  <testcase name="completionRetainsTasksAndEnablesIndividualManagement" classname="com.zenlock.domain.AfterTimerTasksTest" time="0.0"/>
  <testcase name="addOnlyInLockedStateAndTrimWhitespace" classname="com.zenlock.domain.AfterTimerTasksTest" time="0.024"/>
  <testcase name="lockedAndLockingAreAddOnlyNoRemovalCheckOrClear" classname="com.zenlock.domain.AfterTimerTasksTest" time="0.001"/>
  <testcase name="ignoreBlankAndDuplicateInput" classname="com.zenlock.domain.AfterTimerTasksTest" time="0.0"/>
  <testcase name="idleAndCompletedCanClearButNeverAdd" classname="com.zenlock.domain.AfterTimerTasksTest" time="0.0"/>
  <system-out><![CDATA[]]></system-out>
  <system-err><![CDATA[]]></system-err>
</testsuite>
<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.zenlock.domain.CallSafetyTest" tests="6" skipped="0" failures="0" errors="0" timestamp="2026-12-16T03:19:21" hostname="runnervm5g69j" time="0.006">
  <properties/>
  <testcase name="callEndReplacesUnusedGraceWithFiveSecondBuffer" classname="com.zenlock.domain.CallSafetyTest" time="0.004"/>
  <testcase name="graceOnlyActivatesDuringLockedActiveSession" classname="com.zenlock.domain.CallSafetyTest" time="0.0"/>
  <testcase name="noRelockWhenSessionEndsOrAdminRevoked" classname="com.zenlock.domain.CallSafetyTest" time="0.001"/>
  <testcase name="graceSuppressesUserPresentRelockUntilExactExpiry" classname="com.zenlock.domain.CallSafetyTest" time="0.0"/>
  <testcase name="everyCallModeSuppressesRelockEvenBeyondGrace" classname="com.zenlock.domain.CallSafetyTest" time="0.001"/>
  <testcase name="longCallAndAnotherIncomingCallRespectBuffer" classname="com.zenlock.domain.CallSafetyTest" time="0.0"/>
  <system-out><![CDATA[]]></system-out>
  <system-err><![CDATA[]]></system-err>
</testsuite>
<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.zenlock.domain.FocusTest" tests="8" skipped="0" failures="0" errors="0" timestamp="2026-12-16T03:19:21" hostname="runnervm5g69j" time="0.076">
  <properties/>
  <testcase name="wallClockTamperingCannotShortenSameBoot" classname="com.zenlock.domain.FocusTest" time="0.001"/>
  <testcase name="rebootRecoveryAndClamp" classname="com.zenlock.domain.FocusTest" time="0.0"/>
  <testcase name="stateTransitionsAndDoubleLockGuard" classname="com.zenlock.domain.FocusTest" time="0.001"/>
  <testcase name="durationParsingAndMultiDayFormatting" classname="com.zenlock.domain.FocusTest" time="0.021"/>
  <testcase name="selectedWeekdayRecurrenceAndNoDuplicateAtExactTime" classname="com.zenlock.domain.FocusTest" time="0.025"/>
  <testcase name="scheduleOverlapLaterEndWins" classname="com.zenlock.domain.FocusTest" time="0.0"/>
  <testcase name="springGapShiftsForwardAndFallFoldRunsOnce" classname="com.zenlock.domain.FocusTest" time="0.023"/>
  <testcase name="invalidSchedulesRejected" classname="com.zenlock.domain.FocusTest" time="0.001"/>
  <system-out><![CDATA[]]></system-out>
  <system-err><![CDATA[]]></system-err>
</testsuite>

```
