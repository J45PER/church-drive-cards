#!/usr/bin/env bash
# Adds one app's files to that app's GitHub release for a version (`<app>-v<version>`: clive, tasks, satellites or admin), once.
#
# Each app has its own version (docs/VERSIONING.md), so each has its own release, separate from the Home Assistant integration's `v<version>`
# (release.yml). It is made as a pre-release and never "latest", so the Marketplace, which installs the repository's latest release, never
# offers it as an update. The app's files (APKs and Play bundles) are added to it here (the phone app's APK and its watch app's go on one).
# Before the split the apps shared `apps-v<version>`: an app already on that release at this version counts as released.
#
#   RELEASE_PREFIX=tasks tools/publish-release-assets.sh <version> <marker> <file>...   (RELEASE_PREFIX defaults to apps, the old shared tag)
#
# <marker> is the start of an asset name that says this app has already been released at this version (for example
# `church-drive-manager-0.80.0-`). If the release already has such an asset the files are NOT uploaded (the first build of a version is the
# one kept, as before) and the last line printed is `new=false`; otherwise they are uploaded and it is `new=true`. All other output goes to stderr.
# Needs GH_TOKEN and GITHUB_SHA (the commit a new release is made from).
set -euo pipefail
version=${1:?version}; marker=${2:?marker}; shift 2
prefix="${RELEASE_PREFIX:-apps}"
tag="${prefix}-v${version}"
legacy="apps-v${version}"

if [ "$prefix" != "apps" ] && gh release view "$legacy" --json assets --jq '.assets[].name' 2>/dev/null | grep -q "^${marker}"; then
  echo "$legacy already has ${marker}*: this version was released before the apps had their own tags" >&2
  echo "new=false"
  exit 0
fi

if ! gh release view "$tag" >/dev/null 2>&1; then
  # Another job may make it between the check and the create: that is fine, the release exists either way.
  gh release create "$tag" --prerelease --latest=false --target "${GITHUB_SHA:?}" --title "$tag" --generate-notes >&2 || gh release view "$tag" >/dev/null
fi

if gh release view "$tag" --json assets --jq '.assets[].name' | grep -q "^${marker}"; then
  echo "$tag already has ${marker}*: not adding these files" >&2
  echo "new=false"
  exit 0
fi

gh release upload "$tag" "$@" --clobber >&2
echo "new=true"
