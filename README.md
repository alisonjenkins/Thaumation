# Thaumation

An addon for [Thaumaturge](https://www.curseforge.com/projects/1628024), for Minecraft 1.21.1 on NeoForge.
It is in early development, and 0.1 is the first version to play.

It adds a Thaumation tab to the Thaumonomicon. It appears once you have unlocked Thaumaturge's artifice and
warded jars, and finished the entry that leads to it. In 0.7 it holds these things:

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
- **Gyre**: an Eddy folded around a Void Seed. It holds 128 kinds and 32,768 items, bears eight Moorings, and its
  streams reach 128 blocks. It sleeps, and keeps what it has safe, until it is called. Crouch and touch it with an
  empty hand to take the seed back.
- **Runed Mooring**: for a Gyre only. Ordo gives it 96 more kinds, Vacuos 32,768 more items. Touch a standing Brass
  Mooring with one to swap them. Put full Moorings on opposite sides of the Heart, or the Gyre wobbles and gives off a
  little flux.
- **Sigils of Offering and Making**: for the Spouts of a Gyre. An offered chest keeps its things, but the Heart's
  screen shows them and the storm fetches them when asked. A Make Spout learns what an Engine makes, or is shown what
  another device makes. Then you can ask the storm for a thing that it does not have: it shows the whole plan, and
  begins once you agree.
- **The Oven**: three blocks each way, built around a campfire and woken with Salis Mundus. Set a dish on its sill,
  such as a cake or bread, and drop the ingredients down the chimney. It bakes more of the same into the chest in front.
  It needs no fuel. A Make Spout on the chimney learns the dish, so a Gyre can have it baked.
- **The Calling**: wakes a sleeping storm. Touch it with a wand, near two filled Moorings and jars of Ordo, Vacuos and
  Motus. Then answer each Mooring that the storm pulls at. Two slips are forgiven. The client config has
  `reduced_effects` for less wind and fewer runes.

With [CC: Tweaked](https://modrinth.com/mod/cc-tweaked) 1.123 there is also the **Lunar Mind**: a computer that woke, on a
desk or as the head of a golem. Its programs can talk to your storm, as the next part shows.

The limits are in the server config. The graphics card works out the motion, so thousands of items cost very little
time per frame, with shader packs too.

It needs Thaumaturge 1.2.1 or newer, and the mods that Thaumaturge needs (Curios and Lithostitched).

## Programs for a Lunar Mind

Touch the Heart or a Ring with your wand, and then the Lunar Mind, or your golem that has one. From then on its programs
act in your name: they can do what you have researched, with what is yours. Ordinary computers find none of this.

| `require(...)` | What it can do |
|---|---|
| `thaumation.aura` | `vis()`, `flux()`, `pollution()` from 0 to 1, `moon()`, all where the mind stands. Needs no introduction |
| `thaumation.storm` | `count(item)`, `total()`, `limits()`, `find{name=, aspect=}`, `make(item, amount)`, `send(item, amount, spout)` |
| `thaumation.engines` | `list()`, `find(name)`, and of what you find `work()`, `rest()`, `status()` |
| `thaumation.spouts` | `list()`, `find(name)`, and of what you find `keep(item, amount)`, `welcome(filter)`, `draw(filter)`, `status()` |
| `golem` (no `require`) | `call(item, amount)` and `sendHome()`, once the Heart has a Ring, besides walking and working as a turtle does |

`make` answers with a job that has `status()`, `wait()` and `cancel()`. Name an Engine or a Spout with a name tag. The moon
is `full`, `waning gibbous`, `third quarter`, `waning crescent`, `new`, `waxing crescent`, `first quarter` or `waxing gibbous`.
What cannot be done answers `nil` and the reason. Everything costs the Motus and the time that it costs without a program.

Keep 64 loaves in the storm of a Gyre that knows how to make bread:

```lua
local storm = require("thaumation.storm")
while true do
  local have, why = storm.count("minecraft:bread")
  if have and have < 64 then
    local job, done
    job, why = storm.make("minecraft:bread", 64 - have)
    if job then done, why = job.wait() end
  end
  if why then print(why) end
  sleep(30)
end
```

Let the Engine named Smith rest while the air is foul, before its Governor has to. The mind judges the air where it
stands itself, so keep it in the same chunk as the Engine:

```lua
local aura = require("thaumation.aura")
local engines = require("thaumation.engines")
while true do
  local smith, why = engines.find("Smith")
  if not smith then
    print(why)
  elseif aura.pollution() > 0.2 then
    smith.rest()
  elseif aura.pollution() < 0.1 then
    smith.work()
  end
  sleep(10)
end
```

Have a golem lay a dozen bricks as it walks backwards, and send home what is left:

```lua
for brick = 1, 12 do
  if golem.getItemCount() == 0 then
    local got, why = golem.call("minecraft:bricks", 64)
    if not got then print(why) break end
  end
  if not golem.back() then break end
  golem.place()
end
golem.sendHome()
```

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
| `dev/script.sh dev/scripts/calling.txt` | An Eddy becomes a Gyre, is called, and wakes. `calling-lost.txt` loses the Calling, `calling-pages.txt` shows the book |
| `dev/scripts/calling-pack.txt` | Only in the full modpack: a whole Calling, plain and with Complementary |
| `dev/script.sh dev/scripts/gyre-bench.txt` | What a Gyre and a Calling cost in each frame, beside an Eddy of the same size |
| `dev/script.sh dev/scripts/zephyr.txt` | The Zephyr beside a few chests: its air, what it carries, its screen, and what one look costs |
| `dev/script.sh dev/scripts/zephyr-looks.txt` | The Zephyr with no shader pack, Complementary and Noble, by day and night. Needs those packs, or the full modpack |
| `dev/scripts/zephyr-pack.txt` | Only in the full modpack: claimed land, modded chests, loot chests and JEI |
| `dev/scripts/sort-buttons.txt` | Only with Inventory Profiles Next: its sorting buttons stay by the player's own items |
| `dev/script.sh dev/scripts/lunar.txt` | A Lunar Mind golem lays bricks by a program beside an ordinary golem, and survives a reload. `lunar-path.txt` plays the whole way there, from the book to a golem that is carried elsewhere. `lunar-bench.txt` and `lunar-bench-work.txt` measure what such golems cost, `lunar-claims.txt` needs FTB Chunks and shows that they keep out of claimed land, `lunar-plain.txt` is for a game without CC: Tweaked |
| `dev/script.sh dev/scripts/making.txt` | A Gyre with Runed Moorings makes cakes in three steps. `making-pages.txt` shows the book, `making-bench.txt` the cost |
| `dev/script.sh dev/scripts/oven.txt` | An Oven is built, woken and given a cake to bake, with its pages in the book. For looking at |
| `dev/script.sh dev/scripts/far-land.txt` | Counts the land that wakes while nobody is near streams that lead out of it. It should be none |
| `dev/upgrade.sh` | Plays worlds with 0.1 to 0.6, opens them with this version, and compares every item, count and entry. The storm in each then becomes a Gyre. The Gyre from 0.6 also gets its Brass Moorings swapped for Runed ones |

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
