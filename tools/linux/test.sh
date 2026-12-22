#!/usr/bin/env bash
# Builds and runs this repo on Linux in a container (podman, or docker), from
# a copy of the working tree: nothing in the tree is changed.
#
#   tools/linux/test.sh [mode] [smoke-regex]
#     mode: bundled (default) - cfltk's prebuilt static libraries
#           system            - a shared libcfltk built against the
#                               distribution's FLTK (Arch Linux image)
#     smoke-regex: which examples the smokes run under Xvfb (default: a
#                  few core ones; all of fp's)
#   SUITES="core fp stress compare soak fpsoak" (default: core) - what to
#     build and run, in that order: the core smoke (examples/upstream/smoke.sh),
#     the fp smoke (examples/fp/smoke.sh, with fltk-effect's regression tests),
#     the stress test (examples/stress), fp-compare (examples/fp/fp-compare.sh:
#     fp and core screenshots byte-identical), the core soak (examples/soak),
#     the fp soak (fp --soak). The soaks last SOAK_SECONDS (default 300); off
#     macOS they can't measure the C heap, so they check resident memory only.
#
# The image is built on first use; sbt's and coursier's downloads are kept
# in a volume (fltk-linux-cache) between runs.
set -euo pipefail

mode=${1:-bundled}
suites=${SUITES:-core}
for s in $suites; do
  case $s in core|fp|stress|compare|soak|fpsoak) ;; *) echo "unknown suite: $s"; exit 1;; esac
done
filter=${2:-}
core_filter=${filter:-'^(cfltk/hello|rs/counter|rs/editor|rs/threads_windows|fltktest/button|sevenguis/counter|learn/recipes/feet_to_metres|regress/event_dispatch|regress/window_show_delete_in_task)$'}
fp_filter=${filter:-.}
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
engine=$(command -v podman || command -v docker) || { echo "podman or docker needed"; exit 1; }
image=fltk-scala-native-linux-$mode

"$engine" build -q -t "$image" -f "$here/Containerfile.$mode" "$here" >/dev/null

# The tree without build output, git data or this machine's native libraries.
COPYFILE_DISABLE=1 tar --no-xattrs -C "$root" --exclude=./.git --exclude=./.claude --exclude=./.bsp --exclude='*/target' \
    --exclude=./target --exclude=./native/lib -cf - . \
  | "$engine" run --rm -i --init -e FLTK_LINK="$mode" -e SUITES="$suites" -e SOAK_SECONDS="${SOAK_SECONDS:-300}" \
      -e CORE_FILTER="$core_filter" -e FP_FILTER="$fp_filter" \
      -v fltk-linux-cache:/root/.cache "$image" bash -c '
set -euo pipefail
tar -xf - -C /work
cd /work
if [[ $FLTK_LINK == bundled ]]; then native/fetch.sh; fi
links=()
for s in $SUITES; do
  case $s in
    core) links+=(upstream/nativeLink);; fp|fpsoak) links+=(fp/nativeLink);; stress) links+=(stress/nativeLink);;
    compare) links+=(upstream/nativeLink fp/nativeLink);; soak) links+=(soak/nativeLink);;
  esac
done
sbt --batch "$(printf "%s\n" "${links[@]}" | sort -u | paste -sd";" -)" >/tmp/link.log 2>&1 || {
  grep -E "undefined|cannot find|error:|ld:|ld\\.lld" /tmp/link.log | sort -u | head -40 || true; exit 1; }
for bin in target/out/native*/scala-*/{upstream/upstream,fp/fp,stress/stress,soak/soak}; do
  [[ -x $bin ]] || continue
  echo "--- $bin needs:"
  readelf -d "$bin" | sed -n "s/.*(NEEDED).*\\[\\(.*\\)\\]/  \\1/p"
  ldd "$bin" | grep "not found" || true
done
echo "---"
Xvfb :99 -screen 0 1280x1024x24 -nolisten tcp >/dev/null 2>&1 &
export DISPLAY=:99
for _ in $(seq 50); do [[ -e /tmp/.X11-unix/X99 ]] && break; sleep 0.1; done
status=0
for s in $SUITES; do
  echo "=== $s"
  case $s in
    core)   SKIP_LINK=1 examples/upstream/smoke.sh "$CORE_FILTER" || status=1;;
    fp)     SKIP_LINK=1 examples/fp/smoke.sh "$FP_FILTER" || status=1;;
    stress) SCALANATIVE_MAX_HEAP_SIZE=32m $(ls target/out/native*/scala-*/stress/stress) || status=1;;
    compare) SKIP_LINK=1 examples/fp/fp-compare.sh "$FP_FILTER" || status=1;;
    soak)   $(ls target/out/native*/scala-*/soak/soak) || status=1;;
    fpsoak) $(ls target/out/native*/scala-*/fp/fp) --soak || status=1;;
  esac
done
exit $status
'
