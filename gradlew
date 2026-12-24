#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
VERSION="9.9.3"
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/zemme-wrapper/gradle-$VERSION"
if [ ! -x "$BASE/bin/gradle" ]; then
  mkdir -p "$(dirname "$BASE")"
  ARCHIVE="${TMPDIR:-/tmp}/gradle-$VERSION-bin.zip"
  echo "Downloading Gradle $VERSION..."
  curl -fL "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$ARCHIVE"
  unzip -q "$ARCHIVE" -d "$(dirname "$BASE")"
  rm -f "$ARCHIVE"
fi
exec "$BASE/bin/gradle" -p "$ROOT" "$@"
