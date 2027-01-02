package thaumation.lunar;

import net.neoforged.fml.ModList;

/**
 * Whether ComputerCraft is there, in a version whose inner classes {@link GolemComputer} is known to fit. A range in
 * neoforge.mods.toml would keep the whole game from starting, where golems without a mind will do.
 */
public final class ComputerCraftVersion {
    private static final String TRIED = "1.123.";

    private ComputerCraftVersion() {
    }

    /** Null without ComputerCraft. */
    public static String loaded() {
        return ModList.get().isLoaded("computercraft") ? ModList.get().getModFileById("computercraft").versionString() : null;
    }

    public static boolean fits(String version) {
        return version.startsWith(TRIED);
    }
}
