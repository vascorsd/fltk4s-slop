#!/usr/bin/env bash
# Runs the fp examples (or those matching the filter) with screenshots on,
# then the core versions of the same examples (examples/upstream), and
# compares each pair byte for byte. A mismatch, or a screenshot only one
# side took, means the two versions don't draw the same UI at the end of the run.
#
# Both sides are captured in the same session on purpose: focus (a text
# cursor is drawn only in an active window), the mouse position (hover
# colors) and the screen scale change the pictures, so comparing with the
# docs/screenshots/ baselines taken earlier gives false differences.
# SKIP_LINK=1 reuses the core binary already built.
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
core="$root/target/fp-core-shots"
rm -rf "$core"; mkdir -p "$core"
names=$(ls "$shots" | sed -E 's/(-[0-9]+)?\.png$//' | sort -u | sed 's|_|/|' | paste -sd'|' -)
if [[ -n "$names" ]]; then
  FLTK_SCREENSHOTS="$core" ../upstream/smoke.sh "^($names)\$" >"$root/target/fp-core-shots.log" 2>&1 \
    || { tail -20 "$root/target/fp-core-shots.log"; echo "core versions failed"; exit 1; }
fi
skip=$(grep -v '^\s*#' compare-skip.txt 2>/dev/null | grep -v '^\s*$' | paste -sd'|' -)
same=0; diff=0; unpaired=0; skipped=0
# Both sides: a screenshot only one version took (a window more or less) fails too.
for b in $({ ls "$shots"; ls "$core"; } | grep '\.png$' | sort -u); do
  name=${b%.png}; name=${name%-[0-9]*}; name=${name/_//}
  if [[ -n "$skip" ]] && echo "$name" | grep -Eq "^($skip)$"; then skipped=$((skipped+1)); continue; fi
  f="$shots/$b"; base="$core/$b"
  if [[ ! -e "$base" ]]; then unpaired=$((unpaired+1)); echo "NO CORE SCREENSHOT: $b"; continue; fi
  if [[ ! -e "$f" ]]; then unpaired=$((unpaired+1)); echo "NO FP SCREENSHOT: $b"; continue; fi
  if cmp -s "$f" "$base"; then same=$((same+1)); else diff=$((diff+1)); echo "DIFFERS: $b"; fi
done
echo "identical: $same, different: $diff, without a partner: $unpaired, skipped (compare-skip.txt): $skipped"
[[ $diff -eq 0 && $unpaired -eq 0 ]] || { echo "compare target/fp-shots/<file> with target/fp-core-shots/<file>"; exit 1; }
