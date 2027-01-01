package thaumation;

import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaJar;
import net.neoforged.neoforge.common.ModConfigSpec;
import thaumation.storage.StormContents;

/** Server settings: saved with the world, and sent to clients by the game. */
public final class Config {
    static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue HEART_KINDS;
    public static final ModConfigSpec.LongValue HEART_ITEMS;

    public static final ModConfigSpec.IntValue MOORING_KINDS;
    public static final ModConfigSpec.LongValue MOORING_ITEMS;
    public static final ModConfigSpec.IntValue MOORING_ESSENTIA;
    public static final ModConfigSpec.IntValue MOORING_REACH;
    public static final ModConfigSpec.IntValue MOORINGS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Lowering a limit never destroys items: a storm over its limits only refuses more.").push("eddy");
        HEART_KINDS = b.comment("Kinds of item an Eddy holds with no Moorings")
                .defineInRange("kinds", 64, 1, StormContents.MAX_KINDS);
        HEART_ITEMS = b.comment("Items of all kinds together that an Eddy holds with no Moorings")
                .defineInRange("items", 8192L, 1L, Long.MAX_VALUE);
        b.pop().push("mooring");
        MOORING_KINDS = b.comment("Kinds of item that a Mooring full of Ordo adds")
                .defineInRange("kinds", 48, 0, StormContents.MAX_KINDS);
        MOORING_ITEMS = b.comment("Items that a Mooring full of Vacuos adds")
                .defineInRange("items", 8192L, 0L, Long.MAX_VALUE);
        MOORING_ESSENTIA = b.comment("Essentia that fills a Mooring")
                .defineInRange("essentia", IEssentiaJar.DEFAULT_CAPACITY, 1, 1_000_000);
        MOORING_REACH = b.comment("How many blocks from the Heart a Mooring can stand")
                .defineInRange("reach", 8, 1, 32);
        MOORINGS = b.comment("Moorings that one Eddy accepts")
                .defineInRange("moorings", 4, 0, 64);
        b.pop();
        SPEC = b.build();
    }

    private Config() {
    }
}
