#!/usr/bin/env bash
# Draws every main screen with the fake Android classes in tools/sim and saves PNGs, so a refactor
# can be checked by comparing before and after. Usage: ./shots.sh OUTDIR   then: ./shots.sh --diff A B
set -euo pipefail
cd "$(dirname "$0")"
if [ "${1:-}" = "--diff" ]; then
  bad=0
  for f in "$2"/*.png; do cmp -s "$f" "$3/$(basename "$f")" || { echo "DIFFERENT: $(basename "$f")"; bad=1; }; done
  [ $bad = 0 ] && echo "all screens identical"; exit $bad
fi
out="$(realpath -m "${1:-shots}")"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/com/blocks/game"
cp -r tools/sim/android "$work/"
cp src/com/blocks/game/*.java tools/sim/Shots.java "$work/com/blocks/game/"
rm -f "$work/com/blocks/game/MainActivity.java" "$work/com/blocks/game/Loop.java"
(cd "$work" && javac -nowarn -d out $(find . -name '*.java') 2>&1 | grep -v Picked || true)
JAVA_TOOL_OPTIONS= java -Djava.awt.headless=true -cp "$work/out" com.blocks.game.Shots "$out" 2>&1 | grep -v Picked
