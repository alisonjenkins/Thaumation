# How the Essentia Engine works inside

Rules that later changes must keep.

- **It changes items and never carries them.** It touches no neighbouring container. Hoppers and golems use its item
  handler: one way in, which accepts only what the shown recipe needs, and nine places out.
- **Ingredients stay where they are until the work is done.** Payment, ingredients, result and leftovers then change
  hands in one step, or not at all.
- **One block, twelve parts.** The part at the lowest corner holds everything. The other parts only point to it, and
  vanish without drops if it is gone.
- **Arcane work uses a stand-in.** Thaumaturge's workbench API needs a player. The Engine checks the real owner's
  research, then hires a stand-in with a UUID of its own that knows only the recipe in hand. The public API cannot
  complete a research entry, so the stand-in's knowledge is read from Thaumaturge's saved format.
- **An absent owner.** Research that was once checked still counts while the owner is away. Research never checked
  does not. The Engine checks again whenever the owner is in the world.
- **Special recipes are refused**, such as repairing tools or copying books, because their result depends on the
  very items used.
- **The Governor** only rests the Engine between pieces of work, and starts it at a kinder level than it stopped at.
- **Sockets** sit in the middle of a block, not in the middle of the side as in the mockup, so that tubes meet them.
