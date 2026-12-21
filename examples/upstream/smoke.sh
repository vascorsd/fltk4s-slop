#!/usr/bin/env bash
# Builds the upstream examples and runs each one in smoke mode (see
# src/main/scala/harness/Main.scala): windows open for a moment, selfTest()
# runs, everything is closed. Fails if any example fails.
#
#   examples/upstream/smoke.sh [filter-regex] [seconds]
#
# Optional environment:
#   FLTK_SCREENSHOTS=<dir>  save each example's windows as PNGs in <dir>
#   SHOTS_MISSING_ONLY=1    ... but only for examples with no screenshot there yet
#   FLTK_RESOURCES=<file>   append "name wall_s cpu_s max_rss_bytes peak_footprint_bytes"
#                           (tab-separated, measured by /usr/bin/time -l) for each run
#   SKIP_LINK=1             use the binary already built
# FLTK_SCHEME and FLTK_SCALING_FACTOR are cleared for each run, so results and
# screenshots do not depend on the environment (docs/FINDINGS.md §13).
set -uo pipefail
# Programs run from examples/ports, where they find assets/ (as with run.sh).
cd "$(dirname "$0")/../ports"
root=$(cd ../.. && pwd)
filter=${1:-.}
secs=${2:-1.0}

mkdir -p "$root/target"
if [[ -z "${SKIP_LINK:-}" ]]; then
  (cd "$root" && sbt --batch upstream/nativeLink) >"$root/target/upstream-link.log" 2>&1 \
    || { tail -40 "$root/target/upstream-link.log"; exit 1; }
fi
bin=$(ls "$root"/target/out/native*/scala-*/upstream/upstream 2>/dev/null | head -1)
[[ -x "$bin" ]] || { echo "binary not found"; exit 1; }

pass=0; fail=0; failed=()
for name in $("$bin" --list | grep -E "$filter"); do
  shots=${FLTK_SCREENSHOTS:-}
  if [[ -n "$shots" && -n "${SHOTS_MISSING_ONLY:-}" && -e "$shots/${name//\//_}.png" ]]; then shots=""; fi
  tf=$(mktemp)
  # macOS: BSD time measures each run (FLTK_RESOURCES); elsewhere no measuring
  timer=(); [[ "$(uname -s)" == Darwin ]] && timer=(/usr/bin/time -l -o "$tf")
  out=$(FLTK_SCREENSHOTS=$shots FLTK_SMOKE=$secs "${timer[@]}" \
        env -u FLTK_SCHEME -u FLTK_SCALING_FACTOR perl -e 'alarm shift; exec @ARGV' 60 "$bin" "$name" 2>&1)
  code=$?
  if [[ -n "${FLTK_RESOURCES:-}" && $code -eq 0 && ${#timer[@]} -gt 0 ]]; then
    awk -v n="$name" '
      /real/ && /user/ { wall=$1; cpu=$3+$5 }
      /maximum resident set size/ { rss=$1 }
      /peak memory footprint/ { peak=$1 }
      END { printf "%s\t%.2f\t%.2f\t%d\t%d\n", n, wall, cpu, rss, peak }' "$tf" >>"$FLTK_RESOURCES"
  fi
  rm -f "$tf"
  # Exit 0 alone isn't enough: a sys.exit(0) inside an example would skip its
  # checks. The harness prints SMOKE OK only after every check passed.
  if [[ $code -eq 0 && "$out" == *"SMOKE OK $name"* ]]; then
    pass=$((pass+1)); echo "ok   $name"
  else
    why="exit $code"
    if [[ $code -eq 0 ]]; then why="exit 0 without SMOKE OK: the checks never ran"
    elif [[ $code -eq 142 ]]; then why="timeout: killed after 60 s"
    elif [[ $code -gt 128 ]]; then why="killed by signal $((code-128)) ($(kill -l $((code-128)) 2>/dev/null))"; fi
    fail=$((fail+1)); failed+=("$name"); echo "FAIL $name ($why)"; echo "$out" | tail -15 | sed 's/^/     /'
  fi
done
echo "passed: $pass, failed: $fail"
[[ $((pass+fail)) -gt 0 ]] || { echo "no example matched '$filter' (or --list failed)"; exit 1; }
[[ $fail -eq 0 ]] || { printf '  %s\n' "${failed[@]}"; exit 1; }
