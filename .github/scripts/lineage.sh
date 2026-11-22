#!/usr/bin/env bash
# Re-signs the release APK with a key lineage (APK Signature Scheme v3), so phones that still hold a build signed
# with the previous key can update to the build signed with the permanent key. Skipped when no previous key is set.
set -euo pipefail

APK="$1"
if [ -z "${OLD_KEYSTORE_BASE64:-}" ] || [ -z "${OLD_KEYSTORE_PASSWORD:-}" ]; then
  echo "no previous key configured, lineage skipped"
  exit 0
fi

TOOLS="$ANDROID_HOME/build-tools/36.0.0"
OLD_JKS="$RUNNER_TEMP/old.jks"
echo "$OLD_KEYSTORE_BASE64" | tr -d '[:space:]' | base64 -d > "$OLD_JKS"

export OLD_KS_PASS="$OLD_KEYSTORE_PASSWORD"
export OLD_KEY_PASS="${OLD_KEY_PASSWORD:-$OLD_KEYSTORE_PASSWORD}"
export NEW_KS_PASS="$SIGNING_STORE_PASSWORD"
export NEW_KEY_PASS="$SIGNING_KEY_PASSWORD"
OLD_ALIAS="${OLD_KEY_ALIAS:-todo}"

"$TOOLS/apksigner" rotate --out "$RUNNER_TEMP/lineage" \
  --old-signer --ks "$OLD_JKS" --ks-key-alias "$OLD_ALIAS" --ks-pass env:OLD_KS_PASS --key-pass env:OLD_KEY_PASS \
  --new-signer --ks "$SIGNING_STORE_FILE" --ks-key-alias "$SIGNING_KEY_ALIAS" --ks-pass env:NEW_KS_PASS --key-pass env:NEW_KEY_PASS

"$TOOLS/apksigner" sign --lineage "$RUNNER_TEMP/lineage" --min-sdk-version 28 \
  --ks "$OLD_JKS" --ks-key-alias "$OLD_ALIAS" --ks-pass env:OLD_KS_PASS --key-pass env:OLD_KEY_PASS \
  --next-signer --ks "$SIGNING_STORE_FILE" --ks-key-alias "$SIGNING_KEY_ALIAS" --ks-pass env:NEW_KS_PASS --key-pass env:NEW_KEY_PASS \
  "$APK"

"$TOOLS/apksigner" verify -v "$APK" | grep -E "Verifies|v3 scheme|v2 scheme"
rm -f "$OLD_JKS"
