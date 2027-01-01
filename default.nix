{ stdenvNoCC, lib, callPackage, python3, magic-vr-memory, magic-vr-pack-server }:
let
  modsToml = lib.importTOML ./src/main/resources/META-INF/neoforge.mods.toml;
  inherit (lib.head modsToml.mods) version;
  jdk = magic-vr-pack-server.jre;
  filename = "vis-storm-${version}.jar";

  # Minecraft's own classes come from ./stubs, as its jars must not reach the binary cache.
  # `gradle stubs` in the dev shell rewrites them from the real jars.
  libraries = lib.mapAttrsToList magic-vr-memory.minecraftMaven {
    "com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar" = "sha256-dmrSoHg/JoeWLIrXTO7MOKKLn3Ki0IXuQ4t4E+ko0Mc=";
    "io/netty/netty-buffer/4.1.97.Final/netty-buffer-4.1.97.Final.jar" = "sha256-pDk/WzlUhsx00DJcm0ExGruVE7oP1++M9G6TRcO/++o=";
    "io/netty/netty-transport/4.1.97.Final/netty-transport-4.1.97.Final.jar" = "sha256-GX/S1sa0r+Z32elb8uNrSaC8q9/OBYNoP7c/KaP1pAc=";
    "io/netty/netty-common/4.1.97.Final/netty-common-4.1.97.Final.jar" = "sha256-qKygyOk0esx1yIXsx0kZXZd1NpqlILknby0RKCEKbBc=";
    "org/apache/commons/commons-lang3/3.14.0/commons-lang3-3.14.0.jar" = "sha256-e5a/PuaJSau1vEZVWawnDgVRWW+jRSP934kOxBjd4Tw=";
    "it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar" = "sha256-tVQ+4I0GLVUc8KXJvA+3BYiwOCB5ApukiUH6nJvopdQ=";
    "org/joml/joml/1.10.5/joml-1.10.5.jar" = "sha256-ysnyL4OnqjPuvac8Fv9SYePLSRG2uvz0x56khgmdDJo=";
    "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar" = "sha256-3Jx7LUjoOW1oiV+JAv+gHkYlPeRN/pJ1M/8JRX6/7sQ=";
    "org/lwjgl/lwjgl-opengl/3.3.3/lwjgl-opengl-3.3.3.jar" = "sha256-UGLadQ5ffsieJ+i2e31A+oxLFokBWeNfgoEWzmyOyh4=";
  } ++ [
    (magic-vr-memory.neoforgeMaven "net/neoforged/bus/8.0.5/bus-8.0.5.jar"
      "sha256-cF4k83dSgJSZpc0MfdMeqr89kzxdOyBgFo6U6e9iWTo=")
  ];
in
stdenvNoCC.mkDerivation {
  pname = "vis-storm";
  inherit version;

  src = lib.fileset.toSource {
    root = ./.;
    fileset = lib.fileset.unions [ ./src/main ./src/test ./stubs ];
  };

  nativeBuildInputs = [ jdk python3 ];

  classpath = lib.concatMapStringsSep ":" toString (magic-vr-memory.platformJars ++ libraries);

  buildPhase = ''
    runHook preBuild
    compile() {
      mkdir -p "build/$1"
      find "$2" -name '*.java' | sort > "build/$1.txt"
      javac --release 21 -proc:none -encoding UTF-8 -d "build/$1" -cp "$3" @"build/$1.txt"
    }
    compile stubs stubs "$classpath"
    compile classes src/main/java "build/stubs:$classpath"
    python3 -I ${../magic-vr-memory/pack.py} ${filename} build/classes src/main/resources
    runHook postBuild
  '';

  doCheck = true;
  checkPhase = ''
    runHook preCheck
    compile tests src/test/java "build/classes:build/stubs:$classpath"
    java -ea -cp "build/tests:build/classes:$classpath" visstorm.UnitTests
    runHook postCheck
  '';

  installPhase = ''
    runHook preInstall
    install -Dm644 ${filename} "$out/${filename}"
    runHook postInstall
  '';

  dontFixup = true;

  passthru = {
    inherit filename;
    devShell = callPackage ./shell.nix { inherit jdk; };
  };

  meta = {
    description = "NeoForge test mod: a storage block whose items fly in a storm";
    license = lib.licenses.unfree;
    platforms = lib.platforms.linux;
  };
}
