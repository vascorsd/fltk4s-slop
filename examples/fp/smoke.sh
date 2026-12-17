#!/usr/bin/env bash
# Builds the fp examples and runs each one in smoke mode (see
# src/main/scala/harness/Main.scala): windows open for a moment, selfTest()
# runs, everything is closed. Fails if any example fails (exit code or no
# "SMOKE OK" line).
#
#   examples/fp/smoke.sh [filter-regex] [seconds]
set -uo pipefail
cd "$(dirname "$0")"
root=$(cd ../.. && pwd)
filter=${1:-.}
secs=${2:-1.0}

mkdir -p "$root/target"
if [[ -z "${SKIP_LINK:-}" ]]; then
  (cd "$root" && sbt --batch fp/nativeLink) >"$root/target/fp-link.log" 2>&1 \
    || { tail -40 "$root/target/fp-link.log"; exit 1; }
fi
bin=$(ls "$root"/target/out/native*/scala-*/fp/fp 2>/dev/null | head -1)
[[ -x "$bin" ]] || { echo "binary not found"; exit 1; }

pass=0; fail=0; failed=()
for name in $("$bin" --list | grep -E "$filter"); do
  out=$(FLTK_SMOKE=$secs env -u FLTK_SCHEME -u FLTK_SCALING_FACTOR perl -e 'alarm shift; exec @ARGV' 60 "$bin" "$name" 2>&1)
  code=$?
  if [[ $code -eq 0 && "$out" == *"SMOKE OK $name"* ]]; then
    pass=$((pass+1)); echo "ok   $name"
  else
    fail=$((fail+1)); failed+=("$name"); echo "FAIL $name (exit $code)"; echo "$out" | tail -15 | sed 's/^/     /'
  fi
done
echo "passed: $pass, failed: $fail"
[[ $fail -eq 0 ]] || { printf '  %s\n' "${failed[@]}"; exit 1; }
