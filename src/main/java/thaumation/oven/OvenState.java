package thaumation.oven;

import net.minecraft.network.chat.Component;

/** What an Oven is doing, or the one thing that keeps it from baking. */
public enum OvenState {
    WAKING("waking"),
    NO_DISH("no_dish"),
    NO_RECIPE("no_recipe"),
    INGREDIENTS("ingredients"),
    SIGNAL("signal"),
    FLUX("flux"),
    FULL("full"),
    BAKING("baking"),
    SLOW("slow");

    private final String key;

    OvenState(String key) {
        this.key = "message.thaumation.oven." + key;
    }

    public Component message() {
        return Component.translatable(key);
    }

    public boolean baking() {
        return this == BAKING || this == SLOW;
    }

    static OvenState of(int ordinal) {
        OvenState[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : WAKING;
    }
}
