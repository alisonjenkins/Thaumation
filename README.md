# Thaumation

A magic mod for Minecraft 1.21.1 on NeoForge, in early development. It is not ready to play.

So far the repository holds one experiment, `thaumation`: a storage block whose items fly around it in a storm.
The graphics card works out the motion, so thousands of items cost very little time per frame.

## Build

You need [Nix](https://nixos.org) with flakes, on x86_64 Linux.

```bash
nix build
```

The jar is in `result/`. The build also runs the unit tests.

## Develop

`nix develop` opens a shell with Java, Gradle and a hidden display for running the real game.

| Command | What it does |
|---|---|
| `gradle runGametest` | Storage tests on a game server |
| `gradle prepareClientRun devClasses` | Prepares the game for the scripts below |
| `dev/script.sh dev/scripts/twin.txt` | Plays a script in the real game and takes pictures |

Worlds, downloads and pictures go to `~/.cache/thaumation`. Set `THAUMATION_WORK` to use another folder.

## Stubs

`stubs/` holds only the names and signatures of Minecraft and NeoForge classes, without their code.
The Nix build compiles against them, so it needs no game files. They never ship in the jar.
`gradle stubs` writes them again.

## Licence

[Thaumation License](LICENSE). You can read, fork and change the code for your own use, and put official releases
in modpacks. You may not publish the mod or a changed version of it.

Minecraft, NeoForge and other mods belong to their owners.
