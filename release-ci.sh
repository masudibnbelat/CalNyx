#!/usr/bin/env bash
# Release via GitHub Actions: commit, tag, push. The workflow
# (.github/workflows/release.yml) builds the signed APK with
# the key from GitHub secrets and publishes the Release.
# No local signing key, no local Android SDK needed.
set -euo pipefail
cd "$(dirname "$0")"

VERSION="${1:-}"
if ! printf '%s' "$VERSION" | grep -Eq '^v[0-9]+\.[0-9]+\.[0-9]+$'; then
    echo "Usage: ./release-ci.sh vX.Y.Z"
    exit 1
fi

if [ -n "$(git status --porcelain)" ]; then
    git add -A
    git commit -m "Release $VERSION"
fi
git tag -f -a "$VERSION" -m "CalNyx $VERSION"

# Push over HTTPS with the gh login if SSH is not accepted.
if ! git push --dry-run origin HEAD 2>/dev/null; then
    ORIGIN="$(git remote get-url origin)"
    HTTPS_URL="$(printf '%s' "$ORIGIN" | sed -E 's#^git@github.com:#https://github.com/#; s#^ssh://git@github.com/#https://github.com/#')"
    if [ "$HTTPS_URL" != "$ORIGIN" ]; then
        git remote set-url origin "$HTTPS_URL"
        gh auth setup-git >/dev/null 2>&1 || true
    fi
fi
git push origin HEAD
git push -f origin "$VERSION"
echo "Tag $VERSION pushed. GitHub Actions is building and publishing the release."
echo "Watch: gh run watch  (or the repo Actions tab)"
