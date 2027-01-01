# Thaumation

> We need to make sure that the design of the flavour text, the entries within the thaumonomicon and how this stuff is all unlocked fits though and is consistent with the thaumaturge and thaumcraft lore.
>
> Alison Jenkins

This rule comes first. It covers everything a player reads or works through: names, tooltips, messages, screens,
recipes and research.

- Use Thaumcraft's words: essentia, vis, aspects, suction, flux, infusion, the Thaumonomicon.
- Never use words from modern technology in the game, such as "network", "storage cell" or "GUI".
- Text belongs in `src/main/resources/assets/thaumation/lang/en_us.json`. Look for a key there before adding one,
  and write new text in the same voice.

## Rules for the code

- Write all code and art from scratch. Copy nothing from Thaumcraft, Thaumic Tinkerer or Thaumaturge.
- Use only Thaumaturge's public API (`com.leclowndu93150.thaumaturge.api`) and its data formats.
- Never lose or duplicate an item. When something does not fit, the caller keeps it.
- Draw only what is stored.
- No camera shake and no full-screen flashes: the mod is also played in VR.

## Working here

- `README.md` lists the commands.
- After using a new Minecraft or NeoForge class or method, run `gradle stubs` and commit the result,
  or the Nix build fails.
- Worlds from every released version must keep loading. Change no id or saved data without a migration,
  and run `dev/upgrade.sh` before a release.
