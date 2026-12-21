#!/usr/bin/env bash
# Builds and runs this repo on Linux in a container (podman, or docker), from
# a copy of the working tree: nothing in the tree is changed.
#
#   tools/linux/test.sh [mode] [smoke-regex]
#     mode: bundled (default) - cfltk's prebuilt static libraries
#           system            - a shared libcfltk built against the
#                               distribution's FLTK (Arch Linux image)
#     smoke-regex: which core examples to run under Xvfb (default: a few)
#
# The image is built on first use; sbt's and coursier's downloads are kept
# in a volume (fltk-linux-cache) between runs.
set -euo pipefail

mode=${1:-bundled}
filter=${2:-'^(cfltk/hello|rs/counter|rs/editor|rs/threads_windows|fltktest/button|sevenguis/counter|learn/recipes/feet_to_metres|regress/event_dispatch|regress/window_show_delete_in_task)$'}
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
engine=$(command -v podman || command -v docker) || { echo "podman or docker needed"; exit 1; }
image=fltk-scala-native-linux-$mode

"$engine" build -q -t "$image" -f "$here/Containerfile.$mode" "$here" >/dev/null

# The tree without build output, git data or this machine's native libraries.
COPYFILE_DISABLE=1 tar --no-xattrs -C "$root" --exclude=./.git --exclude=./.claude --exclude=./.bsp --exclude='*/target' \
    --exclude=./target --exclude=./native/lib -cf - . \
  | "$engine" run --rm -i --init -e FLTK_LINK="$mode" -e SMOKE_FILTER="$filter" \
      -v fltk-linux-cache:/root/.cache "$image" bash -c '
set -euo pipefail
tar -xf - -C /work
cd /work
if [[ $FLTK_LINK == bundled ]]; then native/fetch.sh; fi
sbt --batch upstream/nativeLink >/tmp/link.log 2>&1 || {
  grep -E "undefined|cannot find|error:|ld:|ld\\.lld" /tmp/link.log | sort -u | head -40 || true; exit 1; }
bin=$(ls target/out/native*/scala-*/upstream/upstream)
echo "--- $bin needs:"
readelf -d "$bin" | sed -n "s/.*(NEEDED).*\\[\\(.*\\)\\]/  \\1/p"
ldd "$bin" | grep "not found" || true
echo "---"
Xvfb :99 -screen 0 1280x1024x24 -nolisten tcp >/dev/null 2>&1 &
export DISPLAY=:99
for _ in $(seq 50); do [[ -e /tmp/.X11-unix/X99 ]] && break; sleep 0.1; done
SKIP_LINK=1 examples/upstream/smoke.sh "$SMOKE_FILTER"
'
