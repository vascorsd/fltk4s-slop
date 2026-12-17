#!/usr/bin/env bash
# Runs the fp examples (or those matching the filter) with screenshots on and
# compares each one pixel by pixel with the core version's baseline in
# docs/screenshots/ (same name). A mismatch means the two versions don't
# draw the same UI at the end of the run.
#
#   examples/fp/fp-compare.sh [filter-regex]
#
# Examples whose picture depends on time (clocks, animations, timers) are
# listed in examples/fp/compare-skip.txt (one regex per line, # comments).
set -uo pipefail
cd "$(dirname "$0")"
root=$(cd ../.. && pwd)
shots="$root/target/fp-shots"
rm -rf "$shots"; mkdir -p "$shots"
FLTK_SCREENSHOTS="$shots" ./smoke.sh "${1:-.}" || exit 1
skip=$(grep -v '^\s*#' compare-skip.txt 2>/dev/null | grep -v '^\s*$' | paste -sd'|' -)
same=0; diff=0; nobase=0; skipped=0; bad=()
for f in "$shots"/*.png; do
  [[ -e "$f" ]] || continue
  b=$(basename "$f"); name=${b%.png}; name=${name%-[0-9]*}; name=${name/_//}
  if [[ -n "$skip" ]] && echo "$name" | grep -Eq "^($skip)$"; then skipped=$((skipped+1)); continue; fi
  base="$root/docs/screenshots/$b"
  if [[ ! -e "$base" ]]; then nobase=$((nobase+1)); echo "no baseline: $b"; continue; fi
  if cmp -s "$f" "$base"; then same=$((same+1)); else diff=$((diff+1)); bad+=("$b"); echo "DIFFERS: $b"; fi
done
echo "identical: $same, different: $diff, no baseline: $nobase, skipped (time-dependent): $skipped"
[[ $diff -eq 0 ]] || { echo "compare target/fp-shots/<file> with docs/screenshots/<file>"; exit 1; }
