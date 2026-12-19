#!/bin/sh
# Runs one program of examples/learn, e.g.
#   examples/learn/run.sh recipes.ClickCounter
#   examples/learn/run.sh tictactoe.step7.TicTacToe
# Every program is a plain `object X: def main` using only fltk-core: copy the
# file (or the tutorial step's directory) into your own project.
set -eu
cd "$(dirname "$0")/../.."
case "${1:-}" in
  "" | *[!A-Za-z0-9.]*)
    echo "usage: $0 <program>, one of:" >&2
    grep -rl "def main(" examples/learn/src/main/scala | sed -E 's#examples/learn/src/main/scala/##; s#\.scala$##; s#/#.#g' | sort >&2
    exit 2 ;;
esac
sbt --batch "set learn / Compile / mainClass := Some(\"$1\"); learn/run"
