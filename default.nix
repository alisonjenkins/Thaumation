{ stdenvNoCC, lib, callPackage, python3, magic-vr-memory, magic-vr-pack-server }:
let
  modsToml = lib.importTOML ./src/main/resources/META-INF/neoforge.mods.toml;
  inherit (lib.head modsToml.mods) version;
  jdk = magic-vr-pack-server.jre;
  filename = "vis-storm-${version}.jar";
in
stdenvNoCC.mkDerivation {
  pname = "vis-storm";
  inherit version;

  src = lib.fileset.toSource {
    root = ./.;
    fileset = lib.fileset.unions [ ./src ];
  };

  nativeBuildInputs = [ jdk python3 ];

  classpath = lib.concatMapStringsSep ":" toString magic-vr-memory.platformJars;

  buildPhase = ''
    runHook preBuild
    mkdir -p build/classes
    find src/main/java -name '*.java' | sort > build/classes.txt
    javac --release 21 -proc:none -encoding UTF-8 -d build/classes -cp "$classpath" @build/classes.txt
    python3 -I ${../magic-vr-memory/pack.py} ${filename} build/classes src/main/resources
    runHook postBuild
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
