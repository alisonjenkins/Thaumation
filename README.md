# Thaumation

An addon for [Thaumaturge](https://www.curseforge.com/projects/1628024), for Minecraft 1.21.1 on NeoForge.
It is in early development, and 0.1 is the first version to play.

It adds a Thaumation tab to the Thaumonomicon. It appears once you have unlocked Thaumaturge's artifice and
warded jars, and finished the entry that leads to it. In 0.2 it holds three things:

- **Eddy Heart**: a storm that carries what you give it, 64 kinds and 8,192 items. Everything you see flying is
  really in there. Use an item on it to store it, or an empty hand to call something back.
- **Brass Mooring**: placed near a Heart, it drinks one jar of essentia, once. Ordo lets the storm carry
  48 more kinds, Vacuos 8,192 more items. A Heart takes four.
- **Essentia Engine**: a brass machine that changes its shape for the essentia it holds. With Fabrico it crafts what
  you show it, arcane recipes too, until it has as many as you asked for. Hand it the ingredients, or let hoppers and
  golems do so. It strains the aura a little, and rests when the air is foul. It takes four shapes, but only the
  Fabrico shape does work so far.

The limits are in the server config. The graphics card works out the motion, so thousands of items cost very little
time per frame, with shader packs too.

It needs Thaumaturge 1.2.1 or newer, and the mods that Thaumaturge needs (Curios and Lithostitched).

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
| `gradle runGametest` | Storage, essentia, screen and research tests on a game server |
| `gradle prepareClientRun devClasses` | Prepares the game for the scripts below |
| `dev/script.sh dev/scripts/play.txt` | Plays all of 0.1 in the real game, from the first research on, and takes pictures |
| `dev/script.sh dev/scripts/engine.txt` | The Essentia Engine in every shape. `engine-screen.txt` and `engine-bench.txt` show its screen and its cost |
| `dev/script.sh dev/scripts/zephyr.txt` | The Zephyr beside a few chests: its air, what it carries, its screen, and what one look costs |
| `dev/script.sh dev/scripts/zephyr-looks.txt` | The Zephyr with no shader pack, Complementary and Noble, by day and night. Needs those packs, or the full modpack |
| `dev/scripts/zephyr-pack.txt` | Only in the full modpack: claimed land, modded chests, loot chests and JEI |
| `dev/scripts/sort-buttons.txt` | Only with Inventory Profiles Next: its sorting buttons stay by the player's own items |
| `dev/upgrade.sh` | Plays worlds with the released 0.1 and 0.2, opens them with this version, and compares every item, count and entry |

Worlds, downloads and pictures go to `~/.cache/thaumation`. Set `THAUMATION_WORK` to use another folder.

## Stubs

`stubs/` holds only the names and signatures of Minecraft and NeoForge classes, without their code.
The Nix build compiles against them, so it needs no game files. They never ship in the jar.
Thaumaturge itself is fetched by hash from its own download page, and is not part of this repository or the jar.
`gradle stubs` writes them again.

## Licence

[Thaumation License](LICENSE). You can read, fork and change the code for your own use, and put official releases
in modpacks. You may not publish the mod or a changed version of it.

Minecraft, NeoForge and other mods belong to their owners.
