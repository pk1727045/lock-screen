#!/usr/bin/env python3
"""Audit the final binary, not just the source manifest. Called after apksigner."""
import re
import subprocess
import sys
from pathlib import Path

apk = Path(sys.argv[1])
aapt = sys.argv[2]
allowed = {
    'android.permission.POST_NOTIFICATIONS', 'android.permission.FOREGROUND_SERVICE',
    'android.permission.FOREGROUND_SERVICE_SPECIAL_USE', 'android.permission.RECEIVE_BOOT_COMPLETED',
    'android.permission.SCHEDULE_EXACT_ALARM', 'android.permission.VIBRATE',
}
permissions = subprocess.check_output([aapt, 'dump', 'permissions', str(apk)], text=True)
actual = set(re.findall(r"uses-permission(?:-sdk-\d+)?: name='([^']+)'", permissions))
assert actual and actual <= allowed, f'Unapproved permissions: {actual - allowed}'
badging = subprocess.check_output([aapt, 'dump', 'badging', str(apk)], text=True)
assert "versionCode='2'" in badging and "versionName='1.1.0'" in badging
assert 'application-debuggable' not in badging, 'Debuggable release rejected'
assert re.search(r"(?:minSdkVersion|sdkVersion):'26'", badging) and "targetSdkVersion:'35'" in badging
signature = subprocess.check_output([sys.argv[3], 'verify', '--verbose', '--print-certs', str(apk)], text=True)
assert 'Verified using v2 scheme (APK Signature Scheme v2): true' in signature
assert 'Verified using v3 scheme (APK Signature Scheme v3): true' in signature
assert apk.stat().st_size < 8_000_000, f'APK exceeds 8 MB: {apk.stat().st_size}'
print(f'Final APK allowlist, release metadata, v2/v3 signatures and <8 MB budget: PASS ({apk.stat().st_size} bytes)')
