# Tools for running thaumation in the real game: `nix develop`.
{ mkShell, lib, jdk, mods, gradle_8, sway, xwayland, grim, python3, imagemagick
, libGL, glfw3-minecraft, openal, libpulseaudio, udev, flite
, libx11, libxcursor, libxext, libxrandr, libxxf86vm, libxi, libxinerama }:
let
  # LWJGL loads these by name at run time.
  nativeLibs = [
    libGL openal libpulseaudio udev flite glfw3-minecraft
    libx11 libxcursor libxext libxrandr libxxf86vm libxi libxinerama
  ];
in
mkShell {
  packages = [
    jdk
    (gradle_8.override { java = jdk; })
    sway xwayland grim python3 imagemagick
  ];

  LD_LIBRARY_PATH = lib.makeLibraryPath nativeLibs;
  JAVA_HOME = jdk.home;
  THAUMATION_MODS = mods.requiredFolder;
  THAUMATION_OPTIONAL_MODS = mods.optionalFolder;
  THAUMATION_COMPILE_MODS = lib.concatMapStringsSep ":" toString mods.compile;

  # Everything large goes to disk: /tmp may be a small tmpfs.
  shellHook = ''
    export THAUMATION_WORK="''${THAUMATION_WORK:-$HOME/.cache/thaumation}"
    export THAUMATION_GAME_DIR="$THAUMATION_WORK/game"
    export GRADLE_USER_HOME="$THAUMATION_WORK/gradle"
    export TMPDIR="$THAUMATION_WORK/tmp"
    export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$THAUMATION_WORK/tmp"
    mkdir -p "$THAUMATION_GAME_DIR" "$GRADLE_USER_HOME" "$TMPDIR"
  '';
}
