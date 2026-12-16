$ErrorActionPreference = "Stop"
if ($env:ZENLOCK_STORE_FILE) { if (!(Test-Path $env:ZENLOCK_STORE_FILE)) { throw "Keystore missing" }; exit 0 }
if (Test-Path keystore.properties) { exit 0 }
if (Test-Path zenlock-release.jks) { throw "Existing key without properties; refusing replacement" }
$bytes = New-Object byte[] 24
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$pass = [Convert]::ToBase64String($bytes)
& keytool -genkeypair -noprompt -storetype PKCS12 -keystore zenlock-release.jks -alias zenlock -keyalg RSA -keysize 2048 -validity 10000 -storepass $pass -keypass $pass -dname "CN=ZenLock Local Release,O=ZenLock,C=IN"
if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
"storeFile=../zenlock-release.jks`nstorePassword=$pass`nkeyAlias=zenlock`nkeyPassword=$pass" | Set-Content -Encoding ascii keystore.properties
