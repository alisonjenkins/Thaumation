# The Oven

Bakes dishes that need several ingredients. No fuel, no essentia. A clay cousin of the Infernal Furnace, which works by
the same rules and leaves the furnace's own work alone. `devices.js` holds the approved look (`oven`).

## What it bakes
- Any dish in the item tag `thaumation:oven_dishes` that has an ordinary crafting recipe: cake, pumpkin pie, cookies and
  bread, plus what other mods tag as bread, cookies or pies. Bread is the Oven's job, by Alison's decision.
- The recipe comes from the game. Special recipes are refused, as in the Engine.
- Several recipes: start with the one with the most different ingredients. Crouch and use an empty hand on the sill for the next.
- No extra portions.

## Building it
Wake 27 blocks with Salis Mundus on any of them, once the research entry is finished.

| Layer | Blocks |
|---|---|
| Top | 8 bricks, a brick wall in the middle (the chimney) |
| Middle | 7 bricks, a campfire in the centre, a stone brick slab at the front (the mouth) |
| Bottom | 9 stone bricks |

- The slab shows which way it faces. Match a bottom slab only, so that a double slab isn't swallowed.
- All 27 spaces belong to the Oven, corners included.
- Breaking any block takes it apart: the others turn back into what they were, and dish, ingredients and results drop. No blaze.

## Using it
1. Use a dish on the front: it stands on the sill beside the mouth. An empty hand takes it back.
2. Ingredients go in at the chimney, by hand, hopper, golem or a Spout on top, or by using one on any side.
3. Results and empty buckets go to the container two blocks in front of the centre (the furnace's rule), or onto the floor if there is none.

It accepts only what the dish needs. Something else thrown in hops back out at the front. After a change of dish, what no longer fits comes out of the mouth.

## Running
One batch at a time. Ingredients are used up only when the batch is finished. Check that it fits first; if the chest fills meanwhile, hold the batch.

| Seconds a batch | No bellows | 1 | 2 | 3 |
|---|---|---|---|---|
| With vis | 5 | 4 | 3.1 | 2.3 |
| Without | 10 | 9 | 8.1 | 7.3 |

- 1 vis a batch. At 10% of the aura or less it stops drawing, and bakes slowly.
- One batch in 20 gives off 1 flux. It rests at the flux where an Engine's Governor stops.
- Arcane Bellows on the left, right and back at ground level. That check is not in Thaumaturge's public API: keep the call in one place.
- A redstone signal: finish the batch, then rest. A full chest stops it, and never puts food on the floor.
- All numbers in the server config.

## Look and sound
A brick dome on a stone plinth with a brass rim, the real dish on the sill. Cold: dark mouth. Warm: low orange glow.
Baking: the glow rises, thin smoke from the chimney. Done: one short puff and a soft knock on clay. Goggles show what is
missing or why it rests. Nothing flashes or moves the camera.

## Notes
- Blueprint and dust trigger are data files in Thaumaturge 1.2.1. Keep the furnace's layout: the mouth is opposite the block's facing.
- One block holds everything, in the campfire's place. The other 26 are a part block that remembers what it was and passes clicks on.
- The chimney's top face takes items. Nothing can be taken out there, but it shows what is inside, so that a Keep Spout can count.
  Share a stack evenly over the recipe's spaces, as the Engine does. Milk doesn't stack.
- It must not be in the tag for devices that destroy what they can't smelt.
- A Make Spout on it learns its dish, as on an Engine. The result arrives at the chest, not at that Spout.

## Tests
- All four directions wake; a missing or wrong block doesn't
- Breaking each of the 27 blocks gives everything back, once
- One cake uses 3 milk buckets and returns 3 empty ones
- Wrong items stay in the hopper, thrown ones come back
- A full chest, redstone and foul air each stop it, and nothing is lost
- Saving and reloading in the middle of a batch changes nothing
- The check for recipes that make something from nothing passes with the Oven in the full modpack
- Two Ovens side by side don't mix up their parts
