#!/usr/bin/env bash
# Play a world with the released 0.1, open it with the version in this folder, and compare every item, count and entry.
# usage: dev/upgrade.sh   (inside `nix develop`)
set -euo pipefail
released=5ee322e
here=$(cd "$(dirname "$0")/.." && pwd)
work=${THAUMATION_WORK:?run this inside nix develop}/upgrade
old=$work/$released

play() { # play SOURCE SCRIPT OUTPUT
  (cd "$1" && gradle -q prepareClientRun devClasses classes && dev/script.sh "$here/dev/scripts/upgrade/$2.txt")
  sed -nE 's/^\[[^]]*\] \[[^]]*\] \[[^]]*\]: //; /^\[(Not Secure\] \[)?Server\] (KEPT|PACKED)$/,/^\[(Not Secure\] \[)?Server\] END$/p' \
    "$THAUMATION_WORK/out/client-$2/game.log" > "$work/$3.txt"
}
# Without the script's own lines, and without how many entries the book has, which grows with every version.
part() {
  sed -n "/Server\] $1\$/,/Server\] END\$/p" "$work/$2.txt" | grep -vE '^SCRIPT|^\[System\]' |
    sed -E 's/^(Dev has completed [0-9]+) of [0-9]+/\1/; s/^([A-Z][a-z]+: [0-9]+)\/[0-9]+$/\1/'
}

mkdir -p "$old"
[ -e "$old/build.gradle" ] || git -C "$here" archive "$released" | tar -x -C "$old"
play "$old" make old
play "$here" open new

failed=0
for name in KEPT PACKED; do
  kinds=$(part $name old | grep -o 'n: [0-9]*L' | wc -l)
  [ "$kinds" -ge 49 ] || { echo "$name: the old version wrote only $kinds kinds"; failed=1; }
  diff <(part $name old) <(part $name new) > "$work/$name.diff" && echo "$name: the same, $kinds kinds" || { echo "$name: DIFFERENT, see $work/$name.diff"; failed=1; }
done
# The game shortens long lists, which would hide a loss.
! grep -l -F '...' "$work"/{old,new}.txt || { echo "a list was shortened"; failed=1; }
exit $failed
