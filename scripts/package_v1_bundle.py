#!/usr/bin/env python3
"""Package complete tracked source plus verified original APKs. No private keys."""
from pathlib import Path
import hashlib
import json
import os
import subprocess
import tarfile
import tempfile
import zipfile
import shutil

ROOT = Path(__file__).resolve().parent.parent
DIST = ROOT / 'dist'
HISTORY = [
    ('49701206376', '1470b7b6b917743c1212c42c18d45765cc59d794686651dab3690abbaedb0e1f'),
    ('49701023928', 'bf5ae912883a426c6acec157162a3595720390afd19ad72031b35aa558d43e28'),
]
NAME = 'ZenLock-v1.0.0-complete-source-and-apks'

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def run(*args):
    subprocess.run(args, cwd=ROOT, check=True)

with tempfile.TemporaryDirectory(prefix='zenlock-bundle-') as temp:
    stage = Path(temp) / NAME
    stage.mkdir()
    archive = Path(temp) / 'source.tar'
    run('git', 'archive', '--format=tar', f'--output={archive}', 'HEAD')
    source = stage / 'source'
    source.mkdir()
    with tarfile.open(archive) as tar:
        tar.extractall(source, filter='data')
    # All input is our tracked source; still reject accidental signing material.
    for p in source.rglob('*'):
        if p.is_file():
            assert p.suffix.lower() not in ('.jks', '.keystore'), f'Private key rejected: {p}'
            assert p.name not in ('keystore.properties', 'local.properties'), f'Private config rejected: {p}'
    apks = stage / 'apks'
    apks.mkdir()
    entries = []
    aapt = str(Path(os.environ['ANDROID_HOME']) / 'build-tools/35.0.0/aapt2')
    signer = str(Path(os.environ['ANDROID_HOME']) / 'build-tools/35.0.0/apksigner')
    for index, (run_id, expected) in enumerate(HISTORY):
        origin = DIST / 'historical' / run_id
        origin.mkdir(parents=True, exist_ok=True)
        run('gh', 'run', 'download', run_id, '--repo', os.environ['GITHUB_REPOSITORY'],
            '--name', 'ZenLock-v1.0.0-release-signed', '--dir', str(origin))
        apk = origin / 'ZenLock-v1.0.0-release-signed.apk'
        assert sha(apk) == expected, f'Historical APK checksum mismatch: {run_id}'
        run('python3', 'scripts/verify_apk.py', str(apk), aapt, signer)
        destination = apks if index == 0 else apks / f'earlier-build-{run_id}'
        destination.mkdir(exist_ok=True)
        shutil.copy2(apk, destination / apk.name)
        evidence = stage / 'verification' / f'original-run-{run_id}'
        evidence.mkdir(parents=True)
        for p in origin.iterdir():
            if p.is_file() and p.suffix != '.apk':
                shutil.copy2(p, evidence / p.name)
        entries.append({'path': str((destination / apk.name).relative_to(stage)),
                        'provenance': f'Original retained CI artifact, run {run_id}',
                        'sha256': expected, 'size_bytes': apk.stat().st_size})
    fresh = DIST / 'ZenLock-v1.0.0-release-signed.apk'
    rebuilt = apks / 'rebuilt-restoration'
    rebuilt.mkdir()
    shutil.copy2(fresh, rebuilt / fresh.name)
    entries.append({'path': str((rebuilt / fresh.name).relative_to(stage)),
                    'provenance': 'Fresh signed rebuild of restored v1.0.0 code; different private signing key may apply',
                    'sha256': sha(fresh), 'size_bytes': fresh.stat().st_size})
    current = stage / 'verification' / 'restoration-build'
    current.mkdir(parents=True)
    for name in ('verification-output.txt', 'SHA256SUMS'):
        shutil.copy2(DIST / name, current / name)
    (stage / 'APK-PROVENANCE.json').write_text(json.dumps(entries, indent=2) + '\n')
    (stage / 'README-FIRST.txt').write_text('''ZENLOCK v1.0.0 COMPLETE SOURCE + APK BUNDLE

source/ contains all tracked Kotlin code, XML/vector resources, JVM tests,
Gradle wrapper and pinned build configuration, signing bootstrap scripts,
CI workflow, README and test report. App code is restored to v1.0.0 (code 1).
Private keystores/passwords, .git internals, caches and SDK binaries are excluded.

apks/ZenLock-v1.0.0-release-signed.apk is the EXACT original final v1.0.0 APK
from successful run 49701206376, not a replacement or an unsigned/debug APK.
apks/earlier-build-49701023928/ contains the other retained successful v1.0.0 APK.
apks/rebuilt-restoration/ contains a fresh signed rebuild for completeness.
Every APK passes the permission allowlist, v2/v3 signing and release checks.
See APK-PROVENANCE.json, SHA256SUMS and verification/ for exact evidence.

An earlier failed-audit run (49700526774) produced an APK but never uploaded
that binary; its disposable runner is gone. That exact binary cannot be
recovered and is NOT silently substituted. All retained successful original
v1.0.0 APKs are included. No v1.1.0 code or APK is included in this bundle.

To build: install JDK 17, Android SDK platform 35/build-tools 35.0.0; set
ANDROID_HOME; cd source; ./gradlew testDebugUnitTest lintRelease
verifyReleaseManifest assembleRelease (these task names belong on one command).
On Windows use gradlew.bat. The signing helper generates a private release key.
Do not publish your private key/passwords. Existing build signing keys cannot
be recovered from an APK and are not included here.

INSTALLATION: use the APK directly from apks/. Android may reject installing
v1.0.0 over v1.1.0 (version downgrade) or differently signed builds. If needed,
finish the active session, deactivate Device Administrator, record any local
tasks/settings you need, then uninstall the existing app and install v1.0.0.
UNINSTALLING ERASES LOCAL DATA. A matching already-installed v1.0.0 can use
its matching original APK without a signing-key change.

Physical-device tests are not claimed. Android OS/OEM limitations from the
original README still apply. API code/resource rollback is exact; build-only
packaging support was added to deliver this ZIP reproducibly.
''')
    files = sorted(p for p in stage.rglob('*') if p.is_file())
    (stage / 'SHA256SUMS').write_text(''.join(f'{sha(p)}  {p.relative_to(stage).as_posix()}\n' for p in files))
    out = DIST / f'{NAME}.zip'
    with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for p in sorted(stage.rglob('*')):
            if p.is_file():
                z.write(p, arcname=p.relative_to(stage.parent))
    with zipfile.ZipFile(out) as z:
        assert z.testzip() is None
        assert len([n for n in z.namelist() if n.endswith('.apk')]) == 3
        assert any(n.endswith('/source/gradle/wrapper/gradle-wrapper.jar') for n in z.namelist())
        assert any('/source/app/src/main/res/' in n for n in z.namelist())
    (DIST / 'BUNDLE-SHA256SUMS').write_text(f'{sha(out)}  {out.name}\n')
    print(f'Complete ZIP: {out.name}; {out.stat().st_size} bytes; SHA-256 {sha(out)}')
    print(json.dumps(entries, indent=2))
