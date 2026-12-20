#!/usr/bin/env bash
# Regenerates docs/EXAMPLES.md from the examples: runs every example (or
# those matching the filter) in smoke mode, then writes the catalog
# (provenance, licenses, descriptions, screenshots, memory and CPU).
#
#   docs/gen-examples.sh [filter-regex]
#
# Screenshots in docs/screenshots/ are baselines: only examples that have no
# screenshot yet get one. Set REGEN_SHOTS=1 to overwrite them (use a filter to
# redo just the examples whose look really changed); an example's old
# screenshots that this run didn't rewrite (it shows fewer windows now, or one
# instead of several) are then removed.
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
marker="$root/target/gen-examples.start"
: >"$marker"; sleep 1 # screenshots of this run are newer than the marker
FLTK_SCREENSHOTS="$shots" SHOTS_MISSING_ONLY=$missing_only FLTK_RESOURCES="$fresh" \
  examples/upstream/smoke.sh "${1:-.}"

# REGEN_SHOTS: drop an example's stale screenshots (name.png, name-N.png), only
# for examples that passed now and took at least one new screenshot
if [[ -z "$missing_only" ]]; then
  while read -r n; do
    b="$shots/${n//\//_}"
    files=()
    for f in "$b".png "$b"-[0-9].png "$b"-[0-9][0-9].png; do
      if [[ -e "$f" ]]; then files+=("$f"); fi
    done
    if [[ ${#files[@]} -eq 0 || -z $(find "${files[@]}" -newer "$marker") ]]; then continue; fi
    find "${files[@]}" ! -newer "$marker" -print -delete | sed 's|^.*/|removed stale screenshot |'
  done < <(cut -f1 "$fresh")
fi

# merge: keep old lines for examples not measured now, take the new ones
touch "$res"
awk -F'\t' 'NR==FNR { seen[$1]=1; print; next } !($1 in seen)' "$fresh" "$res" \
  | sort >"$res.tmp" && mv "$res.tmp" "$res"

bin=$(ls "$root"/target/out/native*/scala-*/upstream/upstream | head -1)
"$bin" --catalog screenshots "$shots" "$res" > docs/EXAMPLES.md
echo "wrote docs/EXAMPLES.md ($(ls "$shots" | wc -l | tr -d ' ') screenshots, $(wc -l <"$res" | tr -d ' ') measured)"
