#!/usr/bin/env bash
# Start a run from build.gradle straight with Java, which passes the console through and skips Gradle's start.
# usage: dev/game.sh RUN [JVM ARG...]   (inside `nix develop`, after `gradle prepare<Run>Run`)
#
# RUN is client, packaged, server or packagedServer. THAUMATION_GAME overrides its game folder.
# THAUMATION_OPTIONAL_MODS= (empty) leaves out the mods that Thaumation can do without, in a game folder that never had them.
# THAUMATION_MODS= (empty) keeps the folder's own mods, such as those of a whole modpack.
set -euo pipefail
run=$1; shift
here=$(cd "$(dirname "$0")/.." && pwd)
args=$here/build/moddev
# The merged and sources jars beside these hold the same classes, and loading both is an error.
classpath=$(find "$args/artifacts" -name 'neoforge-*.jar' ! -name '*-merged.jar' ! -name '*-sources.jar' -printf '%p:')
case $run in
  client | server) classpath+=$here/build/classes/java/main:$here/build/resources/main:$here/build/classes/java/dev:$here/build/resources/dev
    export MOD_CLASSES="thaumation%%$here/build/classes/java/main:thaumation%%$here/build/resources/main:thaumationdev%%$here/build/classes/java/dev:thaumationdev%%$here/build/resources/dev" ;;
  packaged) classpath+=$here/build/classes/java/dev:$here/build/resources/dev
    export MOD_CLASSES="thaumationdev%%$here/build/classes/java/dev:thaumationdev%%$here/build/resources/dev" ;;
  packagedServer) ;;
  *) echo "unknown run: $run" >&2; exit 2 ;;
esac
cd "${THAUMATION_GAME:-$THAUMATION_GAME_DIR/$(sed 's/S/-s/' <<<"$run")}"
mkdir -p mods
[ -z "$THAUMATION_MODS" ] || ln -sf "$THAUMATION_MODS"/*.jar mods/
[ -z "${THAUMATION_OPTIONAL_MODS:-}" ] || ln -sf "$THAUMATION_OPTIONAL_MODS"/*.jar mods/
exec java "@$args/${run}RunVmArgs.txt" "$@" -cp "$classpath" "@$args/${run}RunProgramArgs.txt"
