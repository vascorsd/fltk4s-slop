#!/usr/bin/env bash
# Downloads the native pieces the build needs. They're kept out of git (big,
# third-party, reproducible), pinned by version + sha256 here instead:
#
#  - prebuilt cfltk + FLTK static libraries for macOS/arm64, from the cfltk
#    GitHub release (the same files fltk-sys' `fltk-bundled` feature
#    downloads), extracted to lib/static-aarch64-apple-darwin/ (what build.sbt
#    links against);
#  - the fltk-sys crate (cfltk headers = input of tools/bindgen, FLTK sources
#    and docs), extracted to fltk-sys-<version>/.
#
# Only the extracted directories are kept; archives are verified in a temp dir
# and discarded. Anything already extracted is left alone.
#
# Usage: native/fetch.sh [dest-dir]     (default: this script's directory)
set -euo pipefail

CFLTK_VERSION=1.5.24
FLTK_SYS_VERSION=1.5.24
TARGET=aarch64-apple-darwin
DEST="${1:-$(cd "$(dirname "$0")" && pwd)}"

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

# fetch <url> <sha256>: download into $tmp/archive and verify it
fetch() {
  curl -fsSL --proto '=https' -o "$tmp/archive" "$1"
  echo "$2  $tmp/archive" | shasum -a 256 -c - >/dev/null
  echo "verified $1"
}

libs="$DEST/lib/static-$TARGET"
if [ ! -d "$libs" ]; then
  fetch "https://github.com/MoAlyousef/cfltk/releases/download/$CFLTK_VERSION/lib_$TARGET.tar.gz" \
    da3a04db708680c0bec55a73e42d357f5dee958553186a161c25c9e433f273c6
  mkdir -p "$tmp/x" "$DEST/lib"
  tar -xzf "$tmp/archive" -C "$tmp/x"
  mv "$tmp/x/lib" "$libs"
  rm -rf "$tmp/x" "$tmp/archive"
fi

crate="$DEST/fltk-sys-$FLTK_SYS_VERSION"
if [ ! -d "$crate" ]; then
  fetch "https://static.crates.io/crates/fltk-sys/fltk-sys-$FLTK_SYS_VERSION.crate" \
    1c4875e000369874f50a6c09abf99f08ff45b867daa340ffe5965122a849c83b
  mkdir -p "$tmp/x"
  tar -xzf "$tmp/archive" -C "$tmp/x"
  mv "$tmp/x/fltk-sys-$FLTK_SYS_VERSION" "$crate"
fi

echo "native dependencies ready in $DEST"
