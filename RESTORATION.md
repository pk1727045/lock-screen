# ZenLock restored to v1.0.0

All Android code, UI, resources, dependencies, version code/name and original
JVM tests are restored to the v1.0.0 snapshot
`7835c4a53cb3c5eeb7a3140c9b4c36d0b4536a1b`. No v1.1.0 application changes remain.
Git history and old releases are retained rather than destroyed.

Download the **single ZIP** attached to this release:
`ZenLock-v1.0.0-complete-source-and-apks.zip`.

It contains:
- The complete source tree and all resources, Gradle wrapper/build files,
  signing bootstrap scripts, original tests, README and verification report.
- The exact original final v1.0.0 signed release APK from CI run 49701206376.
- The other retained original successful v1.0.0 APK from run 49701023928.
- A fresh signed rebuild of the restored code, clearly labelled separately.
- Per-file checksums, APK provenance and verification evidence.

Private signing keys/passwords and local SDK/build caches are excluded. One
failed-audit run (49700526774) did not retain/upload its APK, so that exact
binary is unavailable; all retained successful v1.0.0 APKs are included. No
v1.1.0 APK is included. Packaging-only CI support was added; app code/resources
match v1.0.0 exactly.

**Downgrading from v1.1.0:** Android may require uninstalling first. Finish the
session and deactivate Device Admin before uninstalling. Record local data you
need: **uninstalling erases tasks/settings/schedules**. Independently generated
release keys are not interchangeable.

Physical-device tests are not claimed. Original platform limitations remain.
