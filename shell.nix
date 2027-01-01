# Tools for running vis-storm in the real game: `nix develop .#vis-storm`.
{ mkShell, lib, jdk, gradle_8, sway, xwayland, grim, python3, imagemagick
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

  # Everything large goes to disk: /tmp may be a small tmpfs.
  shellHook = ''
    export VISSTORM_WORK="''${VISSTORM_WORK:-$HOME/.cache/vis-storm}"
    export VISSTORM_GAME_DIR="$VISSTORM_WORK/game"
    export GRADLE_USER_HOME="$VISSTORM_WORK/gradle"
    export TMPDIR="$VISSTORM_WORK/tmp"
    export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$VISSTORM_WORK/tmp"
    mkdir -p "$VISSTORM_GAME_DIR" "$GRADLE_USER_HOME" "$TMPDIR"
  '';
}
