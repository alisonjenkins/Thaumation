#!/usr/bin/env bash
# Play worlds with every released version, open them with the version in this folder, and compare every item, count and entry.
# usage: dev/upgrade.sh   (inside `nix develop`)
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
work=${THAUMATION_WORK:?run this inside nix develop}/upgrade
failed=0

play() { # play SOURCE SCRIPT OUTPUT
  (cd "$1" && gradle -q prepareClientRun devClasses classes && dev/script.sh "$here/dev/scripts/upgrade/$2.txt")
  sed -nE 's/^\[[^]]*\] \[[^]]*\] \[[^]]*\]: //; /^\[(Not Secure\] \[)?Server\] (KEPT|PACKED)$/,/^\[(Not Secure\] \[)?Server\] END$/p' \
    "$THAUMATION_WORK/out/client-$2/game.log" > "$work/$3.txt"
}
# Without the script's own lines, and without how many entries the book has, which grows with every version.
part() {
  sed -n "/Server\] $1\$/,/Server\] END\$/p" "$work/$2.txt" | grep -vE '^SCRIPT|^\[System\]' |
    sed -E 's/^(Dev has completed [0-9]+) of [0-9]+/\1/; s/^([A-Z][a-z]+: [0-9]+)\/[0-9]+$/\1/' | python3 "$here/dev/upgrade-fields.py"
}
compare() { # compare VERSION WORLD PART PATTERN LEAST, where PATTERN shows that the old version really wrote something
  local name=$1$2-$3 found
  found=$(part "$3" "$1$2-old" | grep -oE "$4" | wc -l)
  [ "$found" -ge "$5" ] || { echo "$name: the old version wrote only $found of $5"; failed=1; }
  diff <(part "$3" "$1$2-old") <(part "$3" "$1$2-new") > "$work/$name.diff" && echo "$name: the same, $found found" ||
    { echo "$name: DIFFERENT, see $work/$name.diff"; failed=1; }
  # The game shortens long lists, which would hide a loss.
  ! grep -l -F '...' "$work/$1$2"-{old,new}.txt || { echo "a list was shortened"; failed=1; }
}
upgrade() { # upgrade VERSION COMMIT WORLD
  local old=$work/$2
  mkdir -p "$old"
  [ -e "$old/build.gradle" ] || git -C "$here" archive "$2" | tar -x -C "$old"
  play "$old" "make$3" "$1$3-old"
  play "$here" "open$3" "$1$3-new"
}

engine=0.2:f4e3014
zephyr=0.3:756b85b
streams=0.4:c234e89
for release in 0.1:5ee322e $engine $zephyr $streams; do
  upgrade "${release%:*}" "${release#*:}" ""
  compare "${release%:*}" "" KEPT 'n: [0-9]*L' 49
  compare "${release%:*}" "" PACKED 'n: [0-9]*L' 49
done
for release in $engine $zephyr $streams; do
  upgrade "${release%:*}" "${release#*:}" -engine
  compare "${release%:*}" -engine KEPT 'thaumaturge:(fabrico|terra)|netherite_ingot|essentia_engine' 8
done
for release in $zephyr $streams; do
  upgrade "${release%:*}" "${release#*:}" -zephyr
  compare "${release%:*}" -zephyr KEPT 'oak_planks|diamond|redstone|golden_apple|thaumation:zephyr' 6
done
upgrade "${streams%:*}" "${streams#*:}" -streams
compare "${streams%:*}" -streams KEPT 'gold_ingot|emerald|bread|netherite_ingot|thaumation:(spout|stream_ring|essentia_engine)|thaumaturge:(fabrico|perditio|aqua|instrumentum)' 14
exit $failed
