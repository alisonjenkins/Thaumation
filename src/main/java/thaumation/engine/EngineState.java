package thaumation.engine;

import net.minecraft.network.chat.Component;

/** What the Engine is doing, or the one thing that keeps it from working. */
public enum EngineState {
    EMPTY("empty"),
    WRONG_ESSENTIA("wrong_essentia"),
    NO_RECIPE("no_recipe"),
    SPECIAL_RECIPE("special_recipe"),
    RESEARCH("research"),
    OWNER_AWAY("owner_away"),
    ENOUGH("enough"),
    INGREDIENTS("ingredients"),
    CRYSTALS("crystals"),
    FULL("full"),
    FLUX("governor_flux"),
    VIS("governor_vis"),
    WORKING("working"),
    UNFIT("unfit");

    private final String key;

    EngineState(String key) {
        this.key = "message.thaumation.engine." + key;
    }

    public Component message() {
        return Component.translatable(key);
    }

    boolean resting() {
        return this == FLUX || this == VIS;
    }

    static EngineState of(int ordinal) {
        EngineState[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : EMPTY;
    }
}
