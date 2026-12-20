#!/usr/bin/env bash
# Downloads the native pieces the build needs. They're kept out of git (big,
# third-party, reproducible), pinned by version + sha256 here instead:
#
#  - prebuilt cfltk + FLTK static libraries for this machine, from the cfltk
#    GitHub release (the same files fltk-sys' `fltk-bundled` feature
#    downloads), extracted to lib/static-<target>/ (what build.sbt links
#    against). Targets: aarch64-apple-darwin, x86_64-apple-darwin,
#    x86_64-unknown-linux-gnu, aarch64-unknown-linux-gnu;
#  - the fltk-sys crate (cfltk headers = input of tools/bindgen, FLTK sources
#    and docs), extracted to fltk-sys-<version>/.
#
# Only the extracted directories are kept; archives are verified in a temp dir
# and discarded. Anything already extracted is left alone.
#
# Usage: native/fetch.sh [dest-dir]     (default: this script's directory)
#        FLTK_TARGET=<target> native/fetch.sh   (another target than this machine's)
#
# On Linux the libraries also need the system's X11, cairo and pango
# libraries at link time (see README.md, "Linux").
set -euo pipefail

CFLTK_VERSION=1.5.24
FLTK_SYS_VERSION=1.5.24
DEST="${1:-$(cd "$(dirname "$0")" && pwd)}"

# The target triple of this machine (build.sbt picks it the same way).
host_target() {
  case "$(uname -s)/$(uname -m)" in
    Darwin/arm64)                 echo aarch64-apple-darwin ;;
    Darwin/x86_64)                echo x86_64-apple-darwin ;;
    Linux/x86_64)                 echo x86_64-unknown-linux-gnu ;;
    Linux/aarch64 | Linux/arm64)  echo aarch64-unknown-linux-gnu ;;
    *) echo "unsupported platform: $(uname -s)/$(uname -m)" >&2; exit 1 ;;
  esac
}
TARGET="${FLTK_TARGET:-$(host_target)}"

# sha256 of each cfltk $CFLTK_VERSION release archive (as GitHub lists them)
case "$TARGET" in
  aarch64-apple-darwin)      LIB_SHA256=da3a04db708680c0bec55a73e42d357f5dee958553186a161c25c9e433f273c6 ;;
  x86_64-apple-darwin)       LIB_SHA256=952783204869f63885dc762b75bca4f9611f51a2d07d5c6a3764f16b6b709c87 ;;
  x86_64-unknown-linux-gnu)  LIB_SHA256=7b8927f262edf86d2cc81e6cb06afb9f569f79a0d6eb240804f423c17cd11259 ;;
  aarch64-unknown-linux-gnu) LIB_SHA256=32efc048e9c2f16552fefdba91ecf18b103f1c6799fff6839844b88c5862fee7 ;;
  *) echo "no prebuilt cfltk libraries known for $TARGET" >&2; exit 1 ;;
esac

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

sha256_check() { # reads "<hash>  <file>" lines
  if command -v sha256sum >/dev/null; then sha256sum -c - >/dev/null; else shasum -a 256 -c - >/dev/null; fi
}

# fetch <url> <sha256>: download into $tmp/archive and verify it
fetch() {
  curl -fsSL --proto '=https' -o "$tmp/archive" "$1"
  echo "$2  $tmp/archive" | sha256_check
  echo "verified $1"
}

libs="$DEST/lib/static-$TARGET"
if [ ! -d "$libs" ]; then
  fetch "https://github.com/MoAlyousef/cfltk/releases/download/$CFLTK_VERSION/lib_$TARGET.tar.gz" "$LIB_SHA256"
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

echo "native dependencies for $TARGET ready in $DEST"
