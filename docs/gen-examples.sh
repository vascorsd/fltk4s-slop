#!/usr/bin/env bash
# Regenerates docs/EXAMPLES.md from the examples: runs every example (or
# those matching the filter) in smoke mode, then writes the catalog
# (provenance, licenses, descriptions, screenshots, memory and CPU).
#
#   docs/gen-examples.sh [filter-regex]
#
# Screenshots in docs/screenshots/ are baselines: only examples that have no
# screenshot yet get one. Set REGEN_SHOTS=1 to overwrite them (use a filter to
# redo just the examples whose look really changed).
#
# Memory and CPU of each run are merged into docs/example-resources.tsv (one
# line per example, replaced when that example is measured again).
set -euo pipefail
cd "$(dirname "$0")/.."
root=$(pwd)
shots="$root/docs/screenshots"
res="$root/docs/example-resources.tsv"
mkdir -p "$shots" "$root/target"
fresh="$root/target/example-resources.new.tsv"
: >"$fresh"

missing_only=1
[[ -n "${REGEN_SHOTS:-}" ]] && missing_only=""
FLTK_SCREENSHOTS="$shots" SHOTS_MISSING_ONLY=$missing_only FLTK_RESOURCES="$fresh" \
  examples/upstream/smoke.sh "${1:-.}"

# merge: keep old lines for examples not measured now, take the new ones
touch "$res"
awk -F'\t' 'NR==FNR { seen[$1]=1; print; next } !($1 in seen)' "$fresh" "$res" \
  | sort >"$res.tmp" && mv "$res.tmp" "$res"

bin=$(ls "$root"/target/out/native*/scala-*/upstream/upstream | head -1)
"$bin" --catalog screenshots "$shots" "$res" > docs/EXAMPLES.md
echo "wrote docs/EXAMPLES.md ($(ls "$shots" | wc -l | tr -d ' ') screenshots, $(wc -l <"$res" | tr -d ' ') measured)"
