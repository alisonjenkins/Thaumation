package thaumation;

import net.neoforged.neoforge.common.ModConfigSpec;
import thaumation.storage.StormContents;

/** Server settings: saved with the world, and sent to clients by the game. */
public final class Config {
    static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue HEART_KINDS;
    public static final ModConfigSpec.LongValue HEART_ITEMS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Lowering a limit never destroys items: a storm over its limits only refuses more.").push("eddy");
        HEART_KINDS = b.comment("Kinds of item an Eddy holds with no Moorings")
                .defineInRange("kinds", 64, 1, StormContents.MAX_KINDS);
        HEART_ITEMS = b.comment("Items of all kinds together that an Eddy holds with no Moorings")
                .defineInRange("items", 8192L, 1L, Long.MAX_VALUE);
        b.pop();
        SPEC = b.build();
    }

    private Config() {
    }
}
