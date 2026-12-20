#!/bin/sh
# Runs one ported program of examples/ports, e.g.
#   examples/ports/run.sh sevenguis.Counter
# Every program is a plain `object X: def main` using only fltk-core, with the
# license header of the file it was ported from. Its check is upstream's
# `XCheck` (examples/upstream/smoke.sh sevenguis/counter).
set -eu
cd "$(dirname "$0")/../.."
case "${1:-}" in
  "" | *[!A-Za-z0-9.]*)
    echo "usage: $0 <program>, one of:" >&2
    grep -rl "def main(" examples/ports/src/main/scala | sed -E 's#examples/ports/src/main/scala/##; s#\.scala$##; s#/#.#g' | sort >&2
    exit 2 ;;
esac
sbt --batch "set ports / Compile / mainClass := Some(\"$1\"); ports/nativeLink"
# From examples/ports, where the programs find assets/.
cd examples/ports
exec "$(ls ../../target/out/native*/scala-*/ports/ports | head -1)"
