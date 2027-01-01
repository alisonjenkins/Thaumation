#!/usr/bin/env bash
# Play a script from dev/scripts in the real game, unseen, and collect its screenshots and numbers.
# usage: dev/script.sh SCRIPT [RUN]   (inside `nix develop .#vis-storm`, after `gradle prepareClientRun devClasses`)
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
run=${2:-client}
name=$(basename "$1" .txt)
out=$VISSTORM_WORK/out/$run-$name
mkdir -p "$out"
rm -f "${out:?}"/*.png "${out:?}/bench.csv"
"$here/headless.sh" "$here/game.sh" "$run" -Xmx4G "-Dvisstorm.script=$(realpath "$1")" "-Dvisstorm.out=$out" > "$out/game.log" 2>&1 || echo "the game exited with $?"
grep -E "SCRIPT|visstorm.*(ERROR|WARN)|OpenGL debug|Exception|Caused by" "$out/game.log" | cut -c1-300 || true
grep -q "SCRIPT done, 0 failures" "$out/game.log"
