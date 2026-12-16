#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
if [ -n "${ZENLOCK_STORE_FILE:-}" ]; then
  test -f "$ZENLOCK_STORE_FILE" || { echo "Configured release keystore missing" >&2; exit 1; }
  : "${ZENLOCK_STORE_PASSWORD:?Set store password}" "${ZENLOCK_KEY_ALIAS:?Set alias}" "${ZENLOCK_KEY_PASSWORD:?Set key password}"
  echo "Using environment release keystore."
  exit 0
fi
if [ -f keystore.properties ]; then echo "Using local release signing configuration."; exit 0; fi
if [ -e zenlock-release.jks ]; then echo "Existing key without properties: refusing to replace it." >&2; exit 1; fi
umask 077
PASS=$(od -An -N24 -tx1 /dev/urandom | tr -d ' 
')
keytool -genkeypair -noprompt -storetype PKCS12 -keystore zenlock-release.jks -alias zenlock -keyalg RSA -keysize 2048 -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=ZenLock Local Release,O=ZenLock,C=IN"
printf 'storeFile=../zenlock-release.jks
storePassword=%s
keyAlias=zenlock
keyPassword=%s
' "$PASS" "$PASS" > keystore.properties
echo "Generated private local release key. Back up key + properties securely; never commit them."
