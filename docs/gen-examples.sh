#!/usr/bin/env bash
# Regenerates docs/EXAMPLES.md and docs/screenshots/ from the examples:
# runs every example in smoke mode with screenshots on, then writes the
# catalog (provenance, licenses, descriptions, screenshots).
#
#   docs/gen-examples.sh [filter-regex]
set -euo pipefail
cd "$(dirname "$0")/.."
root=$(pwd)
shots="$root/docs/screenshots"
mkdir -p "$shots"
FLTK_SCREENSHOTS="$shots" examples/upstream/smoke.sh "${1:-.}"
bin=$(ls "$root"/target/out/native*/scala-*/upstream/upstream | head -1)
"$bin" --catalog screenshots "$shots" > docs/EXAMPLES.md
echo "wrote docs/EXAMPLES.md ($(ls "$shots" | wc -l | tr -d ' ') screenshots)"
