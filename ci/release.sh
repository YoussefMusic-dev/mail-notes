#!/bin/bash
# Publish the built APK, unless this version already has a release.
set -euo pipefail
APK=$(ls apk/outlook-mail-*.apk | head -1)
VERSION=$(basename "$APK" .apk | sed 's/^outlook-mail-//')
TAG="v$VERSION"
if gh release view "$TAG" --repo "$GITHUB_REPOSITORY" >/dev/null 2>&1; then
  echo "Release $TAG already exists, not touching it"
  exit 0
fi
gh release create "$TAG" "$APK" --repo "$GITHUB_REPOSITORY" --title "$TAG" \
  --notes-file ci/release-notes.md --target "$GITHUB_SHA"
