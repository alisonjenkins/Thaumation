#!/usr/bin/env bash
# Play worlds with every released version, open them with the version in this folder, and compare every item, count and entry.
# usage: dev/upgrade.sh [VERSION]   (inside `nix develop`), for all released versions or only for one, such as 0.6
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
work=${THAUMATION_WORK:?run this inside nix develop}/upgrade
only=${1:-}
failed=0

play() { # play SOURCE SCRIPT OUTPUT
  (cd "$1" && gradle -q prepareClientRun devClasses classes && dev/script.sh "$here/dev/scripts/upgrade/$2.txt")
  sed -nE 's/^\[[^]]*\] \[[^]]*\] \[[^]]*\]: //; /^\[(Not Secure\] \[)?Server\] (KEPT|PACKED|CALLED|SWAPPED)$/,/^\[(Not Secure\] \[)?Server\] END$/p' \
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

called() { # called VERSION: whether the storm that became a Gyre has what it had, and the egg that woke it
  local world=$work/$1-called
  part KEPT "$1-new" | grep -m1 '^-6, -60, 0 ' | grep -oE 'items: \[.*' | grep -oE 'n: [0-9]+L|id: "[^"]*"|damage: [0-9]+' > "$world-before.txt"
  part CALLED "$1-new" | tee "$world.txt" | sed 's/{item: {id: "minecraft:dragon_egg"}, n: 1L}//' | grep -oE 'items: \[.*' | grep -oE 'n: [0-9]+L|id: "[^"]*"|damage: [0-9]+' > "$world-after.txt"
  grep -q 'dragon_egg' "$world.txt" && grep -q 'rank: "gyre"' "$world.txt" && [ -s "$world-before.txt" ] &&
    diff <(sort "$world-before.txt") <(sort "$world-after.txt") > "$world.diff" && echo "$1-called: the same, $(grep -c '^n:' "$world-after.txt") kinds" ||
    { echo "$1-called: DIFFERENT, see $world.diff"; failed=1; }
}

wanted() { # wanted RELEASE...: those of them that were asked for
  for release; do [ -z "$only" ] || [ "${release%:*}" = "$only" ] && echo "$release"; done; true
}

engine=0.2:f4e3014
zephyr=0.3:756b85b
streams=0.4:c234e89
chain=0.5:7d271c0
gyre=0.6:30e10ea
for release in $(wanted 0.1:5ee322e 0.1.2:2810228 $engine $zephyr $streams $chain $gyre); do
  upgrade "${release%:*}" "${release#*:}" ""
  compare "${release%:*}" "" KEPT 'n: [0-9]*L' 49
  compare "${release%:*}" "" PACKED 'n: [0-9]*L' 49
  called "${release%:*}"
done
for release in $(wanted $engine $zephyr $streams $chain $gyre); do
  upgrade "${release%:*}" "${release#*:}" -engine
  compare "${release%:*}" -engine KEPT 'thaumaturge:(fabrico|terra)|netherite_ingot|essentia_engine' 8
done
for release in $(wanted $zephyr $streams $chain $gyre); do
  upgrade "${release%:*}" "${release#*:}" -zephyr
  compare "${release%:*}" -zephyr KEPT 'oak_planks|diamond|redstone|golden_apple|thaumation:zephyr' 6
done
for release in $(wanted $streams $chain $gyre); do
  upgrade "${release%:*}" "${release#*:}" -streams
  compare "${release%:*}" -streams KEPT 'gold_ingot|emerald|bread|netherite_ingot|thaumation:(spout|stream_ring|essentia_engine)|thaumaturge:(fabrico|perditio|aqua|instrumentum)' 14
done
for release in $(wanted $gyre); do
  upgrade "${release%:*}" "${release#*:}" -gyre
  compare "${release%:*}" -gyre KEPT 'gold_ingot|emerald|diamond|bread|netherite_ingot|redstone|"gyre"|brass_mooring' 10
  part SWAPPED "${release%:*}-gyre-new" | grep -q 'n: 9000L\|n: 8[0-9]*L' || { echo "${release%:*}-gyre: the storm lost what it had when its Mooring was swapped"; failed=1; }
done
exit $failed
