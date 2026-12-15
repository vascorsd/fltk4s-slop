#!/usr/bin/env bash
# Downloads the native pieces the build needs. They're kept out of git (big,
# third-party, reproducible), pinned by version + sha256 here instead:
#
#  - prebuilt cfltk + FLTK static libraries, from the cfltk GitHub release
#    (the same files fltk-sys' `fltk-bundled` feature downloads), extracted to
#    lib/static-<target>/ (what build.sbt links against);
#  - the fltk-sys crate (cfltk headers = input of tools/bindgen, FLTK sources
#    and docs), extracted to fltk-sys-<version>/.
#
# Usage: native/fetch.sh [dest-dir]     (default: this script's directory)
set -euo pipefail

CFLTK_VERSION=1.5.24
FLTK_SYS_VERSION=1.5.24
DEST="${1:-$(cd "$(dirname "$0")" && pwd)}"
mkdir -p "$DEST/lib"

# fetch <url> <file> <sha256>: download once, always verify
fetch() {
  local url=$1 out=$2 sha=$3
  if [ ! -f "$out" ]; then
    curl -fsSL --proto '=https' -o "$out.part" "$url"
    mv "$out.part" "$out"
  fi
  echo "$sha  $out" | shasum -a 256 -c -
}

while read -r target sha; do
  tgz="$DEST/lib/lib_$target.tar.gz"
  fetch "https://github.com/MoAlyousef/cfltk/releases/download/$CFLTK_VERSION/lib_$target.tar.gz" "$tgz" "$sha"
  if [ ! -d "$DEST/lib/static-$target" ]; then
    tmp=$(mktemp -d)
    tar -xzf "$tgz" -C "$tmp"
    mv "$tmp/lib" "$DEST/lib/static-$target"
    rmdir "$tmp"
  fi
done <<EOF
aarch64-apple-darwin      da3a04db708680c0bec55a73e42d357f5dee958553186a161c25c9e433f273c6
x86_64-unknown-linux-gnu  7b8927f262edf86d2cc81e6cb06afb9f569f79a0d6eb240804f423c17cd11259
EOF

crate="$DEST/fltk-sys-$FLTK_SYS_VERSION.crate"
fetch "https://static.crates.io/crates/fltk-sys/fltk-sys-$FLTK_SYS_VERSION.crate" "$crate" \
  1c4875e000369874f50a6c09abf99f08ff45b867daa340ffe5965122a849c83b
[ -d "$DEST/fltk-sys-$FLTK_SYS_VERSION" ] || tar -xzf "$crate" -C "$DEST"

echo "native dependencies ready in $DEST"
