#!/usr/bin/env bash
# Runs the fp examples (or those matching the filter) with screenshots on,
# then the core versions of the same examples (examples/upstream), and
# compares them byte for byte, each fp screenshot with the same example's
# core ones (in any order: the windows may be listed in another order). A
# mismatch, or a screenshot only one side took, means the two versions don't
# draw the same UI at the end of the run.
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
# Per example, each fp screenshot may match any of the core ones: their
# numbering follows FLTK's window list, whose order can differ between the
# two runs: FLTK moves a window to its front whenever it looks it up for an
# event (Fl_Window_Driver::find, src/Fl_Window_Driver.cxx#L272-L287; on X11
# for every event), so the order depends on which got the last one.
# A screenshot only one version took (a window more or less) fails too.
for ex in $({ ls "$shots"; ls "$core"; } | grep '\.png$' | sed -E 's/(-[0-9]+)?\.png$//' | sort -u); do
  name=${ex/_//}
  fps=($(ls "$shots" | grep -E "^${ex}(-[0-9]+)?\.png$" || true))
  cores=($(ls "$core" | grep -E "^${ex}(-[0-9]+)?\.png$" || true))
  if [[ -n "$skip" ]] && echo "$name" | grep -Eq "^($skip)$"; then
    skipped=$((skipped + (${#fps[@]} > ${#cores[@]} ? ${#fps[@]} : ${#cores[@]}))); continue
  fi
  left=()
  for f in ${fps[@]+"${fps[@]}"}; do
    hit=""
    for i in "${!cores[@]}"; do
      if cmp -s "$shots/$f" "$core/${cores[$i]}"; then hit=$i; break; fi
    done
    if [[ -n "$hit" ]]; then same=$((same+1)); unset "cores[$hit]"; cores=(${cores[@]+"${cores[@]}"})
    else left+=("$f"); fi
  done
  for f in ${left[@]+"${left[@]}"}; do
    if [[ ${#cores[@]} -gt 0 ]]; then diff=$((diff+1)); echo "DIFFERS: $f (from all of $name's core screenshots)"; cores=(${cores[@]:1})
    else unpaired=$((unpaired+1)); echo "NO CORE SCREENSHOT: $f"; fi
  done
  for c in ${cores[@]+"${cores[@]}"}; do unpaired=$((unpaired+1)); echo "NO FP SCREENSHOT: $c"; done
done
echo "identical: $same, different: $diff, without a partner: $unpaired, skipped (compare-skip.txt): $skipped"
[[ $diff -eq 0 && $unpaired -eq 0 ]] || { echo "compare target/fp-shots/<file> with target/fp-core-shots/<file>"; exit 1; }
