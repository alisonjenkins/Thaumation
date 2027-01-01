{ stdenvNoCC, lib, callPackage, python3, jdk21 }:
let
  modsToml = lib.importTOML ./src/main/resources/META-INF/neoforge.mods.toml;
  inherit (lib.head modsToml.mods) version;
  jdk = jdk21;
  filename = "thaumation-${version}.jar";
  mods = callPackage ./nix/mods.nix { };
in
stdenvNoCC.mkDerivation {
  pname = "thaumation";
  inherit version;

  src = lib.fileset.toSource {
    root = ./.;
    fileset = lib.fileset.unions [ ./src/main ./src/test ./stubs ./LICENSE ];
  };

  nativeBuildInputs = [ jdk python3 ];

  classpath = lib.concatMapStringsSep ":" toString
    (callPackage ./nix/compile-jars.nix { } ++ [ mods.thaumaturge ]);

  buildPhase = ''
    runHook preBuild
    compile() {
      mkdir -p "build/$1"
      find "$2" -name '*.java' | sort > "build/$1.txt"
      javac --release 21 -proc:none -encoding UTF-8 -d "build/$1" -cp "$3" @"build/$1.txt"
    }
    compile stubs stubs "$classpath"
    compile classes src/main/java "build/stubs:$classpath"
    install -Dm644 LICENSE build/license/META-INF/LICENSE
    python3 -I ${./nix/pack.py} ${filename} build/classes src/main/resources build/license
    runHook postBuild
  '';

  doCheck = true;
  checkPhase = ''
    runHook preCheck
    compile tests src/test/java "build/classes:build/stubs:$classpath"
    java -ea -cp "build/tests:build/classes:$classpath" thaumation.UnitTests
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
    devShell = callPackage ./shell.nix { inherit jdk mods; };
  };

  meta = {
    description = "Addon for Thaumaturge: an Eddy Heart keeps your things in a storm you can see";
    license = lib.licenses.unfree;
    platforms = lib.platforms.linux;
  };
}
