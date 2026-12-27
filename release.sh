#!/usr/bin/env bash
# CalNyx one-command build + push + GitHub release.
#
# Usage (from the project folder, e.g. VS Code terminal):
#   ./release.sh                    # auto patch bump: v3.4.2 -> v3.4.3
#   ./release.sh --minor            # v3.4.2 -> v3.5.0
#   ./release.sh --major            # v3.4.2 -> v4.0.0
#   ./release.sh v3.5.0             # exact version
#   ./release.sh v3.5.0 "Fix clipboard and root key"
#   ./release.sh -y                 # skip the confirmation prompt
#   ./release.sh --dry-run          # show the plan, change nothing
#
# What it does, in order:
#   1. Checks Java 17+, Android SDK, git and GitHub CLI (gh).
#   2. Commits all current changes (if any).
#   3. Creates the version tag (the APK versionName comes from
#      this tag - see app/build.gradle.kts).
#   4. Builds the release APK (assembleRelease).
#      If the build fails, the local tag is removed again so you
#      can fix the code and re-run with the same version.
#   5. Pushes the branch and the tag to GitHub.
#   6. Creates the GitHub Release with the APK attached
#      (CalNyx-vX.Y.Z.apk) and auto-generated release notes.
#      If the release already exists, the APK is re-uploaded.
#
# Re-running after a push/release failure is safe: if HEAD is
# already tagged and there are no new changes, that same version
# is reused instead of bumping again.
#
# One-time setup needed on this computer:
#   - JDK 17 or newer
#   - Android SDK (ANDROID_HOME set, or ~/Android/Sdk, or
#     local.properties with sdk.dir)
#   - GitHub CLI:  gh auth login
# Gradle itself is NOT required: if ./gradlew and gradle are both
# missing, Gradle 9.9.4 is downloaded once and the wrapper files
# are generated and committed, so later builds just work.

set -euo pipefail

cd "$(dirname "$0")"

# ---------- arguments ----------
BUMP="patch"
VERSION=""
COMMIT_MSG=""
ASSUME_YES=0
DRY_RUN=0

for arg in "$@"; do
    case "$arg" in
        -y|--yes) ASSUME_YES=1 ;;
        --dry-run) DRY_RUN=1 ;;
        --major|--minor|--patch) BUMP="${arg#--}" ;;
        v[0-9]*.[0-9]*.[0-9]*|[0-9]*.[0-9]*.[0-9]*)
            VERSION="v${arg#v}" ;;
        -h|--help)
            sed -n '2,40p' "$0" | sed 's/^# \{0,1\}//'
            exit 0 ;;
        *)
            if [ -z "$COMMIT_MSG" ]; then COMMIT_MSG="$arg";
            else COMMIT_MSG="$COMMIT_MSG $arg"; fi ;;
    esac
done

say()  { printf '\n==> %s\n' "$*"; }
warn() { printf 'WARNING: %s\n' "$*" >&2; }
die()  { printf '\nERROR: %s\n' "$*" >&2; exit 1; }

# ---------- git state ----------
command -v git >/dev/null 2>&1 || die "git not found. Install git first."
git rev-parse --is-inside-work-tree >/dev/null 2>&1 \
    || die "This folder is not a git repository."
git remote get-url origin >/dev/null 2>&1 \
    || die "No 'origin' remote. Add it: git remote add origin https://github.com/masudibnbelat/CalNyx.git"

BRANCH="$(git branch --show-current)"
[ -n "$BRANCH" ] || die "Detached HEAD - switch to a branch first (git switch main)."

HAS_CHANGES=0
[ -n "$(git status --porcelain)" ] && HAS_CHANGES=1

# ---------- version ----------
RESUME=0
if [ -z "$VERSION" ]; then
    HEAD_TAG="$(git tag --points-at HEAD | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -n 1 || true)"
    if [ "$HAS_CHANGES" -eq 0 ] && [ -n "$HEAD_TAG" ]; then
        # Resume mode: previous run committed + tagged but did not
        # finish pushing/releasing. Reuse that version.
        VERSION="$HEAD_TAG"
        RESUME=1
        say "HEAD is already tagged $VERSION with no new changes - resuming that release."
    else
        LATEST="$(git tag --list 'v[0-9]*.[0-9]*.[0-9]*' | sort -V | tail -n 1)"
        [ -n "$LATEST" ] || LATEST="v0.0.0"
        IFS='.' read -r MAJ MIN PAT <<< "${LATEST#v}"
        case "$BUMP" in
            major) MAJ=$((MAJ + 1)); MIN=0; PAT=0 ;;
            minor) MIN=$((MIN + 1)); PAT=0 ;;
            patch) PAT=$((PAT + 1)) ;;
        esac
        VERSION="v${MAJ}.${MIN}.${PAT}"
    fi
fi

echo "$VERSION" | grep -Eq '^v[0-9]+\.[0-9]+\.[0-9]+$' \
    || die "Version must look like v1.2.3 (got: $VERSION)"

APK_NAME="CalNyx-${VERSION}.apk"
[ -n "$COMMIT_MSG" ] || COMMIT_MSG="Release $VERSION"

say "Plan"
echo "  Branch        : $BRANCH"
echo "  Version       : $VERSION"
echo "  Commit message: $COMMIT_MSG"
echo "  Changes       : $([ "$HAS_CHANGES" -eq 1 ] && echo 'yes - will be committed' || echo 'none')"
echo "  APK           : $APK_NAME (attached to the GitHub Release)"
if [ "$HAS_CHANGES" -eq 1 ]; then
    echo "  Files to commit:"
    git status --short | sed 's/^/    /'
fi

if [ "$DRY_RUN" -eq 1 ]; then
    say "Dry run - nothing was changed."
    exit 0
fi

if [ "$ASSUME_YES" -eq 0 ]; then
    printf '\nBuild, push and publish %s to GitHub? [y/N] ' "$VERSION"
    read -r ANSWER
    case "$ANSWER" in
        y|Y|yes|YES) ;;
        *) die "Cancelled. Nothing was changed." ;;
    esac
fi

# ---------- preflight: Java ----------
command -v java >/dev/null 2>&1 \
    || die "Java not found. Install JDK 17 or newer and try again."
JAVA_MAJOR="$(java -version 2>&1 | head -n 1 | sed -E 's/.*version "([0-9]+).*/\1/')"
case "$JAVA_MAJOR" in
    ''|*[!0-9]*) warn "Could not read Java version - continuing." ;;
    *) [ "$JAVA_MAJOR" -ge 17 ] \
        || die "Java $JAVA_MAJOR found, but this project needs JDK 17+. Install JDK 17 and try again." ;;
esac

# ---------- preflight: GitHub CLI ----------
command -v gh >/dev/null 2>&1 || die "GitHub CLI (gh) not found.
Install it from https://cli.github.com then run: gh auth login"
gh auth status >/dev/null 2>&1 || die "GitHub CLI is not logged in. Run: gh auth login"

# PUSH FIX (2026-12-27): the build succeeded and only then did
# "git push" die with "Permission denied (publickey)" - origin
# was SSH but this machine has no SSH key GitHub accepts (fresh
# Arch install), while gh was already logged in. Check push
# access BEFORE commit/tag/build: if SSH auth fails, switch
# origin to HTTPS and let gh's credential helper do the push.
ORIGIN_URL="$(git remote get-url origin)"
case "$ORIGIN_URL" in
    git@github.com:*|ssh://git@github.com/*)
        SSH_OUT="$(ssh -T -o BatchMode=yes -o ConnectTimeout=5 \
            -o StrictHostKeyChecking=accept-new git@github.com 2>&1 || true)"
        case "$SSH_OUT" in
            *"successfully authenticated"*) ;;
            *)
                REPO_PATH="${ORIGIN_URL#git@github.com:}"
                REPO_PATH="${REPO_PATH#ssh://git@github.com/}"
                say "SSH key not accepted by GitHub - switching origin to HTTPS (gh login)..."
                gh auth setup-git >/dev/null 2>&1 || true
                git remote set-url origin "https://github.com/$REPO_PATH"
                echo "origin is now https://github.com/$REPO_PATH"
                ;;
        esac
        ;;
esac
git push --dry-run origin "HEAD:$BRANCH" >/dev/null 2>&1 \
    || die "Push to origin would fail (auth or non-fast-forward). Fix first, then re-run:
  gh auth login && gh auth setup-git
  git remote set-url origin https://github.com/masudibnbelat/CalNyx.git
or add an SSH key: ssh-keygen -t ed25519 && gh ssh-key add ~/.ssh/id_ed25519.pub"

# ---------- preflight: signing key ----------
# SIGNING FIX (2026-12-27): the old debug key is lost, so a
# proper release key is generated ONCE here and then reused
# forever - no key to type, ever again. It lives outside the
# project in ~/.config/calnyx with a second copy in
# ~/calnyx-signing-backup. A preserved debug key from the
# earlier fix (alias androiddebugkey) is replaced by the new
# proper key, and the recorded cert fingerprint is reset.
SIGN_DIR="$HOME/.config/calnyx"
SIGN_PROPS="$SIGN_DIR/signing.properties"
if [ -f "$SIGN_PROPS" ] && grep -q '^keyAlias=androiddebugkey' "$SIGN_PROPS"; then
    say "Replacing preserved debug key with a proper release key (one time)..."
    rm -f "$SIGN_PROPS" "$SIGN_DIR/calnyx.jks" "$SIGN_DIR/cert-sha256.txt"
    rm -rf "$HOME/calnyx-signing-backup"
fi
if [ ! -f "$SIGN_PROPS" ] && [ ! -f signing.properties ] && [ ! -f keystore.properties ]; then
    command -v keytool >/dev/null 2>&1 \
        || die "keytool not found - install JDK 17+ (it provides keytool) and re-run."
    mkdir -p "$SIGN_DIR"
    if command -v openssl >/dev/null 2>&1; then
        SIGN_PASS="$(openssl rand -hex 24)"
    else
        SIGN_PASS="$(head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n')"
    fi
    say "Generating permanent CalNyx release signing key (one time)..."
    keytool -genkeypair -v \
        -keystore "$SIGN_DIR/calnyx.jks" \
        -alias calnyx \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$SIGN_PASS" -keypass "$SIGN_PASS" \
        -dname "CN=CalNyx, O=masudibnbelat, C=BD" >/dev/null 2>&1 \
        || die "Could not generate the signing key with keytool."
    printf 'storeFile=calnyx.jks\nstorePassword=%s\nkeyAlias=calnyx\nkeyPassword=%s\n' \
        "$SIGN_PASS" "$SIGN_PASS" > "$SIGN_PROPS"
    unset SIGN_PASS
    chmod 600 "$SIGN_DIR/calnyx.jks" "$SIGN_PROPS" 2>/dev/null || true
    mkdir -p "$HOME/calnyx-signing-backup"
    cp "$SIGN_DIR/calnyx.jks" "$SIGN_PROPS" "$HOME/calnyx-signing-backup/"
    chmod 600 "$HOME/calnyx-signing-backup/"* 2>/dev/null || true
    say "Permanent signing key created in $SIGN_DIR (+ backup in ~/calnyx-signing-backup)"
    warn "Keep a copy of ~/calnyx-signing-backup somewhere safe (USB/cloud). Losing both copies breaks updates again."
fi

if [ -f "$SIGN_PROPS" ] && [ ! -f "$SIGN_DIR/calnyx.jks" ]; then
    if [ -f "$HOME/calnyx-signing-backup/calnyx.jks" ]; then
        cp "$HOME/calnyx-signing-backup/calnyx.jks" "$SIGN_DIR/calnyx.jks"
        say "Signing key restored from ~/calnyx-signing-backup"
    else
        die "signing.properties exists but $SIGN_DIR/calnyx.jks is missing and no backup found. Restore the key - building with a new key would break updates."
    fi
fi

# ---------- preflight: Android SDK ----------
# SDK FIX (2026-12-27): /opt/android-sdk from the Arch package is
# read-only for the user and its old tools/bin/sdkmanager crashes
# on modern JDKs (NoClassDefFoundError javax/xml/bind), so the
# licences were never accepted and the build died after ~4 min.
# Now: only a WRITABLE SDK with the modern cmdline-tools (or the
# needed packages already installed) counts; otherwise the
# cmdline-tools are downloaded once into ~/Android/Sdk and used
# from there. Build-tools is 36.0.0 - that is what Gradle asked
# for in the failed log, not 35.0.0.
sdk_usable() {
    [ -n "$1" ] && [ -d "$1" ] && [ -w "$1" ] || return 1
    [ -f "$1/cmdline-tools/latest/bin/sdkmanager" ] && return 0
    [ -f "$1/cmdline-tools/latest/bin/sdkmanager.bat" ] && return 0
    [ -d "$1/platforms/android-37.2" ] && \
        [ -d "$1/build-tools/36.0.0" ] && \
        [ -f "$1/licenses/android-sdk-license" ]
}

SDK_DIR=""
LOCAL_SDK=""
if [ -f local.properties ]; then
    LOCAL_SDK="$(sed -n 's/^sdk\.dir=//p' local.properties | head -n 1 | sed 's/\\:/:/g; s/\\\\/\//g')"
fi
WIN_SDK=""
if [ -n "${LOCALAPPDATA:-}" ] && command -v cygpath >/dev/null 2>&1; then
    WIN_SDK="$(cygpath -u "$LOCALAPPDATA")/Android/Sdk"
fi
for CANDIDATE in \
    "$HOME/Android/Sdk" \
    "${ANDROID_HOME:-}" \
    "${ANDROID_SDK_ROOT:-}" \
    "$LOCAL_SDK" \
    "$WIN_SDK" \
    "$HOME/Library/Android/sdk" \
    "/opt/android-sdk" \
    "/usr/lib/android-sdk" \
    "/c/Users/${USER:-}/AppData/Local/Android/Sdk"; do
    if sdk_usable "$CANDIDATE"; then SDK_DIR="$CANDIDATE"; break; fi
done

if [ -z "$SDK_DIR" ] && ! command -v cygpath >/dev/null 2>&1; then
    # No usable SDK (missing, read-only, or only the old crashing
    # tools/bin/sdkmanager): bootstrap cmdline-tools into the
    # home SDK once. release.sh then installs the platform and
    # build-tools below, so this is the whole SDK setup.
    SDK_DIR="$HOME/Android/Sdk"
    say "No usable Android SDK found - downloading cmdline-tools into $SDK_DIR (one time)..."
    mkdir -p "$SDK_DIR/cmdline-tools"
    TOOLS_ZIP="$(mktemp -t android-cmdline-tools.XXXXXX.zip)"
    TOOLS_DIR="$(mktemp -d -t android-cmdline-tools.XXXXXX)"
    TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
    if command -v curl >/dev/null 2>&1; then
        curl -fL --progress-bar -o "$TOOLS_ZIP" "$TOOLS_URL" \
            || die "Could not download Android cmdline-tools from $TOOLS_URL"
    elif command -v wget >/dev/null 2>&1; then
        wget -O "$TOOLS_ZIP" "$TOOLS_URL" \
            || die "Could not download Android cmdline-tools from $TOOLS_URL"
    else
        die "Need curl or wget to download the Android SDK cmdline-tools."
    fi
    if command -v unzip >/dev/null 2>&1; then
        unzip -q -o "$TOOLS_ZIP" -d "$TOOLS_DIR" \
            || die "Could not unzip the Android cmdline-tools."
    elif command -v python3 >/dev/null 2>&1; then
        python3 -m zipfile -e "$TOOLS_ZIP" "$TOOLS_DIR" \
            || die "Could not unzip the Android cmdline-tools."
    else
        die "Need unzip or python3 to unpack the Android SDK cmdline-tools."
    fi
    rm -rf "$SDK_DIR/cmdline-tools/latest"
    mv "$TOOLS_DIR/cmdline-tools" "$SDK_DIR/cmdline-tools/latest" \
        || die "Android cmdline-tools download had an unexpected layout."
    rm -rf "$TOOLS_DIR" "$TOOLS_ZIP"
fi
[ -n "$SDK_DIR" ] && sdk_usable "$SDK_DIR" || die "Android SDK not found or not usable.
Windows: double-click setup-windows.bat in this folder (installs
JDK 17, GitHub CLI and the SDK), then re-run ./release.sh"
# Gradle (Java) on Windows cannot parse a sdk.dir with single
# backslashes (C:\\Users\\... -> "filename syntax is incorrect"),
# so always (re)write sdk.dir with forward slashes. This also
# repairs a broken local.properties left by an older run.
if command -v cygpath >/dev/null 2>&1; then
    SDK_DIR="$(cygpath -m "$SDK_DIR")"
fi
export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
if [ -f local.properties ]; then
    grep -v '^sdk\.dir=' local.properties > local.properties.tmp || true
    mv local.properties.tmp local.properties
fi
printf 'sdk.dir=%s\n' "$SDK_DIR" >> local.properties
echo "local.properties sdk.dir=$SDK_DIR (gitignored)"

# Accept SDK licences and install the platform/build-tools this
# project needs, if they are missing. Only the modern
# cmdline-tools sdkmanager is used - the old tools/bin one
# crashes on modern JDKs and must never be picked again.
SDKMANAGER=""
for CANDIDATE in \
    "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager.bat" \
    "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager"; do
    if [ -f "$CANDIDATE" ]; then SDKMANAGER="$CANDIDATE"; break; fi
done
if [ ! -d "$SDK_DIR/build-tools/36.0.0" ] || [ ! -d "$SDK_DIR/platforms/android-37.2" ] || [ ! -f "$SDK_DIR/licenses/android-sdk-license" ]; then
    [ -n "$SDKMANAGER" ] || die "sdkmanager not found in $SDK_DIR/cmdline-tools/latest - cannot install platform 37.2 / build-tools 36."
    say "Accepting Android SDK licences + installing platform 37.2 / build-tools 36 (one time)..."
    if [[ "$SDKMANAGER" == *.bat ]] && command -v cygpath >/dev/null 2>&1; then
        WIN_SDKMANAGER="$(cygpath -w "$SDKMANAGER")"
        WIN_SDK="$(cygpath -w "$SDK_DIR")"
        yes | cmd //c "\"$WIN_SDKMANAGER\" --sdk_root=\"$WIN_SDK\" --licenses" >/dev/null 2>&1 || true
        cmd //c "\"$WIN_SDKMANAGER\" --sdk_root=\"$WIN_SDK\" \"platform-tools\" \"platforms;android-37.2\" \"build-tools;36.0.0\"" \
            || die "SDK package install failed - see the sdkmanager output above."
    else
        yes | "$SDKMANAGER" --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
        "$SDKMANAGER" --sdk_root="$SDK_DIR" "platform-tools" "platforms;android-37.2" "build-tools;36.0.0" \
            || die "SDK package install failed - see the sdkmanager output above."
    fi
    # Fail HERE, before commit/tag/build, if anything is still
    # missing - not 4 minutes into Gradle.
    [ -d "$SDK_DIR/build-tools/36.0.0" ] && \
        [ -d "$SDK_DIR/platforms/android-37.2" ] && \
        [ -f "$SDK_DIR/licenses/android-sdk-license" ] \
        || die "SDK still incomplete in $SDK_DIR (need platforms/android-37.2, build-tools/36.0.0 and accepted licences)."
fi

# ---------- preflight: Gradle ----------
GRADLE_CMD=""
if [ -x ./gradlew ]; then
    GRADLE_CMD="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
    GRADLE_CMD="gradle"
else
    # No wrapper and no Gradle: download Gradle 9.9.4 once (the
    # version in gradle/wrapper/gradle-wrapper.properties).
    GRADLE_VERSION="9.9.4"
    CACHE_DIR="${XDG_CACHE_HOME:-$HOME/.cache}/calnyx-gradle"
    GRADLE_HOME="$CACHE_DIR/gradle-$GRADLE_VERSION"
    if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
        say "Gradle not found - downloading Gradle $GRADLE_VERSION (one time)..."
        mkdir -p "$CACHE_DIR"
        ZIP="$CACHE_DIR/gradle-$GRADLE_VERSION-bin.zip"
        URL="https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
        if command -v curl >/dev/null 2>&1; then
            curl -fL --progress-bar -o "$ZIP" "$URL"
            curl -fsSL -o "$ZIP.sha256" "$URL.sha256" || true
        elif command -v wget >/dev/null 2>&1; then
            wget -O "$ZIP" "$URL"
            wget -q -O "$ZIP.sha256" "$URL.sha256" || true
        else
            die "Need curl or wget to download Gradle. Install Gradle manually instead."
        fi
        if [ -s "$ZIP.sha256" ] && command -v sha256sum >/dev/null 2>&1; then
            EXPECTED="$(awk '{print $1}' "$ZIP.sha256")"
            ACTUAL="$(sha256sum "$ZIP" | awk '{print $1}')"
            [ "$EXPECTED" = "$ACTUAL" ] \
                || die "Gradle download checksum mismatch - delete $ZIP and re-run."
            echo "Gradle download checksum OK."
        fi
        if command -v unzip >/dev/null 2>&1; then
            unzip -q -o "$ZIP" -d "$CACHE_DIR"
        elif command -v python3 >/dev/null 2>&1; then
            python3 -m zipfile -e "$ZIP" "$CACHE_DIR"
        else
            die "Need unzip or python3 to extract Gradle."
        fi
    fi
    GRADLE_CMD="$GRADLE_HOME/bin/gradle"
fi

# Generate the wrapper if it is missing, so the repo becomes
# self-building (gradlew + wrapper jar get committed below).
if [ ! -x ./gradlew ]; then
    say "Generating Gradle wrapper files (gradlew)..."
    "$GRADLE_CMD" wrapper --gradle-version 9.9.4 >/dev/null
    chmod +x ./gradlew
    GRADLE_CMD="./gradlew"
    HAS_CHANGES=1
fi

# ---------- tag must be free (unless resuming) ----------
# A local tag left by a run that built fine but failed to push
# is a resume, not an error - even when the version was given
# explicitly. The tag section below moves it onto HEAD if a fix
# commit landed since. Only a tag already on GitHub pointing
# elsewhere is fatal (checked there via ls-remote).
if [ "$RESUME" -eq 0 ] && git rev-parse "$VERSION" >/dev/null 2>&1; then
    if git ls-remote --exit-code --tags origin "refs/tags/$VERSION" >/dev/null 2>&1; then
        die "Tag $VERSION is already on GitHub. Pick another version: ./release.sh vX.Y.Z"
    fi
    RESUME=1
    say "Local tag $VERSION exists but is not on GitHub - resuming that release."
fi

# ---------- commit ----------
if [ "$HAS_CHANGES" -eq 1 ]; then
    say "Committing changes..."
    git add -A
    git commit -m "$COMMIT_MSG"
else
    echo "No changes to commit."
fi

# ---------- tag ----------
if git rev-parse "$VERSION" >/dev/null 2>&1; then
    if [ "$(git rev-list -n 1 "$VERSION")" = "$(git rev-parse HEAD)" ]; then
        echo "Tag $VERSION already exists on HEAD - reusing it."
    elif git ls-remote --exit-code --tags origin "refs/tags/$VERSION" >/dev/null 2>&1; then
        die "Tag $VERSION is already on GitHub but points to another commit. Pick another version."
    else
        # Resume mode and the wrapper commit moved HEAD: move the
        # not-yet-pushed tag onto the new HEAD.
        git tag -f -a "$VERSION" -m "CalNyx $VERSION"
        echo "Moved local tag $VERSION onto HEAD."
    fi
else
    say "Tagging $VERSION..."
    git tag -a "$VERSION" -m "CalNyx $VERSION"
fi

# ---------- build ----------
say "Building release APK ($VERSION)..."
if ! "$GRADLE_CMD" assembleRelease; then
    # Roll the tag back so the same version can be retried after
    # fixing the build. The commit stays.
    git tag -d "$VERSION" >/dev/null 2>&1 || true
    die "Build failed. Tag $VERSION was removed - fix the error above and re-run ./release.sh"
fi

BUILT_APK="app/build/outputs/apk/release/app-release.apk"
[ -f "$BUILT_APK" ] || die "Build finished but APK not found at $BUILT_APK"
cp -f "$BUILT_APK" "$APK_NAME"
echo "APK ready: $APK_NAME ($(du -h "$APK_NAME" | cut -f1))"

# Cert fingerprint guard: if the signing key ever changes, stop
# BEFORE push/release instead of publishing an APK no installed
# copy can update to.
APKSIGNER=""
for CANDIDATE in \
    "$SDK_DIR/build-tools/36.0.0/apksigner" \
    "$SDK_DIR/build-tools/36.0.0/apksigner.bat"; do
    if [ -f "$CANDIDATE" ]; then APKSIGNER="$CANDIDATE"; break; fi
done
if [ -n "$APKSIGNER" ]; then
    CERT_SHA="$("$APKSIGNER" verify --print-certs "$APK_NAME" 2>/dev/null \
        | sed -n 's/.*SHA-256 digest: //p' | head -n 1 | tr -d ' \r')"
    if [ -n "$CERT_SHA" ]; then
        echo "Signing cert SHA-256: $CERT_SHA"
        CERT_FILE="$SIGN_DIR/cert-sha256.txt"
        if [ -f "$CERT_FILE" ]; then
            [ "$(cat "$CERT_FILE")" = "$CERT_SHA" ] \
                || die "Signing key CHANGED (cert fingerprint mismatch). This APK cannot update the installed app. Restore the old key (see KI-HOICHE.txt) or delete $CERT_FILE if the change is intended."
        else
            mkdir -p "$SIGN_DIR"
            printf '%s\n' "$CERT_SHA" > "$CERT_FILE"
            echo "Cert fingerprint recorded in $CERT_FILE"
        fi
    fi
fi

# ---------- push ----------
say "Pushing branch $BRANCH and tag $VERSION to GitHub..."
git push origin "$BRANCH"
git push origin "$VERSION"

# ---------- GitHub release ----------
if gh release view "$VERSION" >/dev/null 2>&1; then
    say "Release $VERSION already exists - re-uploading the APK..."
    gh release upload "$VERSION" "$APK_NAME" --clobber
else
    say "Creating GitHub Release $VERSION with $APK_NAME..."
    gh release create "$VERSION" "$APK_NAME" \
        --title "CalNyx $VERSION" \
        --generate-notes
fi

RELEASE_URL="$(gh release view "$VERSION" --json url --jq .url 2>/dev/null || true)"
say "Done!"
echo "  Version : $VERSION"
echo "  APK     : $APK_NAME"
[ -n "$RELEASE_URL" ] && echo "  Release : $RELEASE_URL"
