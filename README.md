# Thaumation

An addon for [Thaumaturge](https://www.curseforge.com/projects/1628024), for Minecraft 1.21.1 on NeoForge.
It is in early development, and 0.1 is the first version to play.

It adds a Thaumation tab to the Thaumonomicon. It appears once you have unlocked Thaumaturge's artifice and
warded jars, and finished the entry that leads to it. In 0.5 it holds these things:

- **Eddy Heart**: a storm that carries what you give it, 64 kinds and 8,192 items. Everything you see flying is
  really in there. Use an item on it to store it, or an empty hand to call something back.
- **Brass Mooring**: placed near a Heart, it drinks one jar of essentia, once. Ordo lets the storm carry
  48 more kinds, Vacuos 8,192 more items. A Heart takes four.
- **Essentia Engine**: a brass machine that changes its shape, and its work, for the essentia it holds. With Fabrico
  it crafts what you show it, arcane recipes too. With Perditio it crushes stone to gravel and sand, with Aqua it
  washes powder to concrete and moss off stone, and with Instrumentum it cuts stone to the shape you choose. It only
  changes what it is given: hoppers, golems or Spouts do the carrying. It strains the aura a little, and rests when
  the air is foul.
- **Zephyr**: a breeze that gathers what the chests around it hold onto one screen, where you can take, store and craft.
- **Brass Ring and Spouts**: streams of items between a Heart's storm and chests or Engines. Motus drives them. A
  Draw Spout takes, a Welcome Spout gives, and a Keep Spout holds a set number.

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
| `dev/script.sh dev/scripts/works.txt` | Crushing, washing and cutting, and a whole chain from storm to Engine and back. `works-close.txt` is for looking at it |
| `dev/scripts/works-pack.txt` | Only in the full modpack: the same work with its recipes, JEI and Complementary |
| `dev/gains.py recipes.jsonl` | Checks that the Engine's recipes make nothing from nothing among all of a modpack's recipes, which `works-pack.txt` writes down. Needs Python with scipy |
| `dev/script.sh dev/scripts/zephyr.txt` | The Zephyr beside a few chests: its air, what it carries, its screen, and what one look costs |
| `dev/script.sh dev/scripts/zephyr-looks.txt` | The Zephyr with no shader pack, Complementary and Noble, by day and night. Needs those packs, or the full modpack |
| `dev/scripts/zephyr-pack.txt` | Only in the full modpack: claimed land, modded chests, loot chests and JEI |
| `dev/scripts/sort-buttons.txt` | Only with Inventory Profiles Next: its sorting buttons stay by the player's own items |
| `dev/upgrade.sh` | Plays worlds with 0.1 to 0.4, opens them with this version, and compares every item, count and entry |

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
