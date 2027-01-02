package thaumation;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What each player chooses for their own eyes. */
public final class ClientConfig {
    static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue REDUCED_EFFECTS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        REDUCED_EFFECTS = b.comment("Show only what is needed to call a storm: no wind, no pulsing, and few runes")
                .define("reduced_effects", false);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
