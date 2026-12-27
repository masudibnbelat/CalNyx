#!/usr/bin/env bash
# One-time: put the permanent CalNyx signing key into GitHub
# Actions secrets, then delete every local copy. After this,
# releases are built by .github/workflows/release.yml on tag
# push - the key never lives on this PC again.
set -euo pipefail
cd "$(dirname "$0")"

command -v gh >/dev/null 2>&1 || { echo "gh CLI not found"; exit 1; }
gh auth status >/dev/null 2>&1 || { echo "Run: gh auth login"; exit 1; }
REPO="$(gh repo view --json nameWithOwner --jq .nameWithOwner)"
echo "Repo: $REPO"

if gh secret list --repo "$REPO" 2>/dev/null | grep -q '^CALNYX_KEYSTORE_BASE64'; then
    echo "CALNYX signing secrets already exist - not overwriting the permanent key."
    exit 0
fi

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
LOCAL_DIR="$HOME/.config/calnyx"

if [ -f "$LOCAL_DIR/calnyx.jks" ] && [ -f "$LOCAL_DIR/signing.properties" ] \
    && ! grep -q '^keyAlias=androiddebugkey' "$LOCAL_DIR/signing.properties"; then
    # A proper local key already exists: upload THAT one so
    # continuity is kept, then delete the local copies.
    echo "Uploading existing local signing key to GitHub secrets..."
    cp "$LOCAL_DIR/calnyx.jks" "$TMP/calnyx.jks"
    STORE_PASS="$(sed -n 's/^storePassword=//p' "$LOCAL_DIR/signing.properties")"
    KEY_ALIAS="$(sed -n 's/^keyAlias=//p' "$LOCAL_DIR/signing.properties")"
    KEY_PASS="$(sed -n 's/^keyPassword=//p' "$LOCAL_DIR/signing.properties")"
else
    command -v keytool >/dev/null 2>&1 || { echo "keytool not found - install JDK 17+"; exit 1; }
    echo "Generating permanent signing key (in a temp folder only)..."
    if command -v openssl >/dev/null 2>&1; then
        STORE_PASS="$(openssl rand -hex 24)"
    else
        STORE_PASS="$(head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n')"
    fi
    KEY_ALIAS="calnyx"
    KEY_PASS="$STORE_PASS"
    keytool -genkeypair -v \
        -keystore "$TMP/calnyx.jks" \
        -alias "$KEY_ALIAS" \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$STORE_PASS" -keypass "$KEY_PASS" \
        -dname "CN=CalNyx, O=masudibnbelat, C=BD" >/dev/null 2>&1
fi

base64 -w0 "$TMP/calnyx.jks" > "$TMP/keystore.b64"
gh secret set CALNYX_KEYSTORE_BASE64 --repo "$REPO" < "$TMP/keystore.b64"
printf '%s' "$STORE_PASS" | gh secret set CALNYX_STORE_PASSWORD --repo "$REPO"
printf '%s' "$KEY_ALIAS" | gh secret set CALNYX_KEY_ALIAS --repo "$REPO"
printf '%s' "$KEY_PASS" | gh secret set CALNYX_KEY_PASSWORD --repo "$REPO"
unset STORE_PASS KEY_PASS

# Key now lives only in GitHub secrets: remove local copies.
rm -rf "$LOCAL_DIR" "$HOME/calnyx-signing-backup"
echo "Done. Signing key is in GitHub Actions secrets; local copies deleted."
echo "Release from now on: ./release-ci.sh vX.Y.Z"
