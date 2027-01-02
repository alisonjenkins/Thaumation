package thaumation;

import java.util.List;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaJar;
import net.neoforged.neoforge.common.ModConfigSpec;
import thaumation.storage.StormContents;

/** Server settings: saved with the world, and sent to clients by the game. */
public final class Config {
    static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue HEART_KINDS;
    public static final ModConfigSpec.LongValue HEART_ITEMS;
    public static final ModConfigSpec.BooleanValue EDDY_SLEEPS;

    public static final ModConfigSpec.IntValue GYRE_KINDS;
    public static final ModConfigSpec.LongValue GYRE_ITEMS;
    public static final ModConfigSpec.IntValue GYRE_MOORINGS;
    public static final ModConfigSpec.IntValue GYRE_REACH;
    public static final ModConfigSpec.IntValue GYRE_RATE;

    public static final ModConfigSpec.IntValue CALLING_MOORINGS;
    public static final ModConfigSpec.IntValue CALLING_REACH;
    public static final ModConfigSpec.IntValue CALLING_ESSENTIA;
    public static final ModConfigSpec.IntValue CALLING_PULLS;
    public static final ModConfigSpec.IntValue CALLING_WINDOW;
    public static final ModConfigSpec.IntValue CALLING_LENGTH;
    public static final ModConfigSpec.IntValue CALLING_SLIPS;
    public static final ModConfigSpec.IntValue CALLING_LEAVE;
    public static final ModConfigSpec.IntValue CALLING_FLUX;
    public static final ModConfigSpec.IntValue MOORING_KINDS;
    public static final ModConfigSpec.LongValue MOORING_ITEMS;
    public static final ModConfigSpec.IntValue RUNED_KINDS;
    public static final ModConfigSpec.LongValue RUNED_ITEMS;
    public static final ModConfigSpec.BooleanValue GYRE_WOBBLES;
    public static final ModConfigSpec.DoubleValue GYRE_WOBBLE_FLUX;
    public static final ModConfigSpec.DoubleValue GYRE_WOBBLE_MOST;
    public static final ModConfigSpec.IntValue MOORING_ESSENTIA;
    public static final ModConfigSpec.IntValue MOORING_REACH;
    public static final ModConfigSpec.IntValue MOORINGS;

    public static final ModConfigSpec.IntValue ENGINE_ESSENTIA;
    public static final ModConfigSpec.IntValue ENGINE_COST;
    public static final ModConfigSpec.IntValue ENGINE_TICKS;
    public static final ModConfigSpec.DoubleValue ENGINE_STRAIN;
    public static final ModConfigSpec.DoubleValue ENGINE_FLUX_STOP;
    public static final ModConfigSpec.DoubleValue ENGINE_FLUX_START;
    public static final ModConfigSpec.DoubleValue ENGINE_VIS_STOP;
    public static final ModConfigSpec.DoubleValue ENGINE_VIS_START;
    public static final ModConfigSpec.DoubleValue ENGINE_SPILL;
    public static final ModConfigSpec.IntValue OVEN_TICKS;
    public static final ModConfigSpec.IntValue OVEN_SLOW_TICKS;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> OVEN_BELLOWS;
    public static final ModConfigSpec.DoubleValue OVEN_VIS;
    public static final ModConfigSpec.DoubleValue OVEN_VIS_STOP;
    public static final ModConfigSpec.IntValue OVEN_FLUX_EVERY;
    public static final ModConfigSpec.IntValue ZEPHYR_REACH;
    public static final ModConfigSpec.IntValue ZEPHYR_CHESTS;
    public static final ModConfigSpec.IntValue STREAM_LINK;
    public static final ModConfigSpec.IntValue STREAM_REACH;
    public static final ModConfigSpec.IntValue STREAM_PLACES;
    public static final ModConfigSpec.IntValue STREAM_RATE;
    public static final ModConfigSpec.DoubleValue STREAM_SPEED;
    public static final ModConfigSpec.DoubleValue STREAM_THIRST;
    public static final ModConfigSpec.IntValue STREAM_ITEMS_PER_MOTUS;
    public static final ModConfigSpec.IntValue STREAM_MOTUS;
    public static final ModConfigSpec.IntValue STREAM_JOURNEYS;
    public static final ModConfigSpec.IntValue SPOUT_QUICK;
    public static final ModConfigSpec.IntValue SPOUT_QUIET;
    public static final ModConfigSpec.IntValue OFFER_KINDS;
    public static final ModConfigSpec.IntValue MAKING_JOBS;
    public static final ModConfigSpec.IntValue MAKING_MOST;
    public static final ModConfigSpec.IntValue MAKING_DEPTH;
    public static final ModConfigSpec.IntValue MAKING_STEPS;
    public static final ModConfigSpec.IntValue MAKING_TRIES;
    public static final ModConfigSpec.IntValue MAKING_AHEAD;
    public static final ModConfigSpec.IntValue MAKING_PATIENCE;
    public static final ModConfigSpec.IntValue GOLEM_DEEDS_PER_VIS;
    public static final ModConfigSpec.DoubleValue GOLEM_VIS_FLOOR;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Lowering a limit never destroys items: a storm over its limits only refuses more.").push("eddy");
        HEART_KINDS = b.comment("Kinds of item an Eddy holds with no Moorings")
                .defineInRange("kinds", 64, 1, StormContents.MAX_KINDS);
        HEART_ITEMS = b.comment("Items of all kinds together that an Eddy holds with no Moorings")
                .defineInRange("items", 8192L, 1L, Long.MAX_VALUE);
        EDDY_SLEEPS = b.comment("Whether a new Eddy is asleep when it is placed, and must be called. Those that are awake stay awake")
                .define("eddy_sleeps", false);
        b.pop().push("gyre");
        GYRE_KINDS = b.comment("Kinds of item a Gyre holds with no Moorings")
                .defineInRange("kinds", 128, 1, StormContents.MAX_KINDS);
        GYRE_ITEMS = b.comment("Items of all kinds together that a Gyre holds with no Moorings")
                .defineInRange("items", 32_768L, 1L, Long.MAX_VALUE);
        GYRE_MOORINGS = b.comment("Moorings that one Gyre accepts")
                .defineInRange("moorings", 8, 0, 64);
        GYRE_REACH = b.comment("How many blocks from the Heart of a Gyre a Ring or a Spout can stand")
                .defineInRange("reach", 128, 1, 256);
        GYRE_RATE = b.comment("Items a second that all the streams of one Gyre move together")
                .defineInRange("rate", 256, 1, 1_000_000);
        GYRE_WOBBLES = b.comment("Whether a Gyre wobbles and gives off flux when a full Mooring has none opposite it")
                .define("wobbles", true);
        GYRE_WOBBLE_FLUX = b.comment("Flux a minute for each full Mooring that has none opposite it")
                .defineInRange("wobble_flux", 0.25, 0.0, 1000.0);
        GYRE_WOBBLE_MOST = b.comment("It gives off none while the flux there has reached this share of the aura's natural vis, as flux does not go away by itself")
                .defineInRange("wobble_most", 0.05, 0.0, 10.0);
        b.pop().push("calling");
        CALLING_MOORINGS = b.comment("Full Moorings that a Calling needs")
                .defineInRange("moorings", 2, 1, 64);
        CALLING_REACH = b.comment("How many blocks from the Heart the jars for a Calling can stand")
                .defineInRange("reach", 8, 1, 32);
        CALLING_ESSENTIA = b.comment("Essentia that one pull of the storm takes, all from one jar")
                .defineInRange("essentia", 8, 1, 1_000_000);
        CALLING_PULLS = b.comment("How many times the storm pulls at a Mooring")
                .defineInRange("pulls", 7, 1, 1000);
        CALLING_WINDOW = b.comment("Ticks that a player has to touch a Mooring before it slips")
                .defineInRange("window", 140, 1, 72_000);
        CALLING_LENGTH = b.comment("Ticks that a Calling takes. It takes longer if more than two pulls would come at once")
                .defineInRange("length", 1200, 1, 1_000_000);
        CALLING_SLIPS = b.comment("Slips that are forgiven")
                .defineInRange("slips", 2, 0, 1000);
        CALLING_LEAVE = b.comment("How many blocks from the Heart whoever began the Calling can go. Further away, it fails")
                .defineInRange("leave", 32, 1, 256);
        CALLING_FLUX = b.comment("Flux that a Calling releases when it fails")
                .defineInRange("flux", 10, 0, 1000);
        b.pop().push("mooring");
        MOORING_KINDS = b.comment("Kinds of item that a Mooring full of Ordo adds")
                .defineInRange("kinds", 48, 0, StormContents.MAX_KINDS);
        MOORING_ITEMS = b.comment("Items that a Mooring full of Vacuos adds")
                .defineInRange("items", 8192L, 0L, Long.MAX_VALUE);
        RUNED_KINDS = b.comment("Kinds of item that a Runed Mooring full of Ordo adds to a Gyre")
                .defineInRange("runed_kinds", 96, 0, StormContents.MAX_KINDS);
        RUNED_ITEMS = b.comment("Items that a Runed Mooring full of Vacuos adds to a Gyre")
                .defineInRange("runed_items", 32_768L, 0L, Long.MAX_VALUE);
        MOORING_ESSENTIA = b.comment("Essentia that fills a Mooring")
                .defineInRange("essentia", IEssentiaJar.DEFAULT_CAPACITY, 1, 1_000_000);
        MOORING_REACH = b.comment("How many blocks from the Heart a Mooring can stand")
                .defineInRange("reach", 8, 1, 32);
        MOORINGS = b.comment("Moorings that one Eddy accepts")
                .defineInRange("moorings", 4, 0, 64);
        b.pop().push("engine");
        ENGINE_ESSENTIA = b.comment("Essentia that an Engine holds. A phial needs room for 10")
                .defineInRange("essentia", 64, 10, 1_000_000);
        ENGINE_COST = b.comment("Essentia that one piece of work takes")
                .defineInRange("fabrico", 1, 0, 10);
        ENGINE_TICKS = b.comment("Ticks that one piece of work takes")
                .defineInRange("ticks", 40, 2, 72_000);
        ENGINE_STRAIN = b.comment("Flux that one piece of work adds to the aura")
                .defineInRange("strain", 0.05, 0.0, 100.0);
        ENGINE_FLUX_STOP = b.comment("The Governor rests the Engine when flux reaches this share of the aura's natural vis")
                .defineInRange("flux_stop", 0.3, 0.0, 10.0);
        ENGINE_FLUX_START = b.comment("A rested Engine starts again when flux falls below this share. Keep it under flux_stop")
                .defineInRange("flux_start", 0.15, 0.0, 10.0);
        ENGINE_VIS_STOP = b.comment("The Governor rests the Engine when vis falls to this share of the aura's natural vis")
                .defineInRange("vis_stop", 0.1, 0.0, 1.0);
        ENGINE_VIS_START = b.comment("A rested Engine starts again when vis rises above this share. Keep it over vis_stop")
                .defineInRange("vis_start", 0.25, 0.0, 1.0);
        ENGINE_SPILL = b.comment("Flux for each essentia that runs out when an Engine is emptied or broken")
                .defineInRange("spill", 0.25, 0.0, 10.0);
        b.pop().push("oven");
        OVEN_TICKS = b.comment("Ticks that a batch takes with vis from the aura")
                .defineInRange("ticks", 100, 2, 72_000);
        OVEN_SLOW_TICKS = b.comment("Ticks that a batch takes without")
                .defineInRange("slow_ticks", 200, 2, 72_000);
        OVEN_BELLOWS = b.comment("Ticks that the first, second and third Arcane Bellows take off a batch")
                .defineList("bellows", List.of(20, 18, 16), () -> 16, ticks -> ticks instanceof Integer number && number >= 0);
        OVEN_VIS = b.comment("Vis that a batch takes from the aura")
                .defineInRange("vis", 1.0, 0.0, 100.0);
        OVEN_VIS_STOP = b.comment("When vis falls to this share of the aura's natural vis, the Oven leaves it alone and bakes slowly")
                .defineInRange("vis_stop", 0.1, 0.0, 1.0);
        OVEN_FLUX_EVERY = b.comment("How many batches it takes to give off 1 flux")
                .defineInRange("flux_every", 20, 1, 1_000_000);
        b.pop().push("zephyr");
        ZEPHYR_REACH = b.comment("How far a Zephyr can be from the chests that it knows, in blocks")
                .defineInRange("reach", 8, 1, 32);
        ZEPHYR_CHESTS = b.comment("Chests that a Zephyr knows. A double chest counts as one")
                .defineInRange("chests", 16, 1, 256);
        b.pop().push("stream");
        STREAM_LINK = b.comment("How many blocks one ribbon of light can stretch")
                .defineInRange("link", 16, 1, 64);
        STREAM_REACH = b.comment("How many blocks from the Heart a Ring or a Spout can stand")
                .defineInRange("reach", 16, 1, 64);
        STREAM_PLACES = b.comment("Rings and Spouts that one Eddy accepts")
                .defineInRange("places", 64, 1, 1024);
        STREAM_RATE = b.comment("Items a second that all the streams of one Eddy move together")
                .defineInRange("rate", 64, 1, 1_000_000);
        STREAM_SPEED = b.comment("Blocks a second that an item travels")
                .defineInRange("speed", 4.6, 0.1, 100.0);
        STREAM_THIRST = b.comment("How many times slower streams are, in speed and in rate, without Motus")
                .defineInRange("thirst", 10.0, 1.0, 1000.0);
        STREAM_ITEMS_PER_MOTUS = b.comment("Items that one Motus moves")
                .defineInRange("items_per_motus", 256, 1, 1_000_000);
        STREAM_MOTUS = b.comment("Motus that the streams of one Eddy keep ready")
                .defineInRange("motus", 16, 1, 1_000_000);
        STREAM_JOURNEYS = b.comment("Stacks that one Eddy can have on their way at once")
                .defineInRange("journeys", 256, 1, 100_000);
        b.pop().push("spout");
        SPOUT_QUICK = b.comment("Ticks between two looks of a Spout at a busy chest")
                .defineInRange("quick", 4, 1, 1200);
        OFFER_KINDS = b.comment("Kinds of item that one Spout with a Sigil of Offering shows to the storm")
                .defineInRange("offer_kinds", 256, 1, 4096);
        SPOUT_QUIET = b.comment("Ticks between two looks of a Spout at a chest where nothing happens. It gets there step by step")
                .defineInRange("quiet", 100, 1, 72_000);
        b.pop().push("making");
        MAKING_JOBS = b.comment("Things that one Gyre can be making at once")
                .defineInRange("jobs", 32, 1, 1024);
        MAKING_MOST = b.comment("How many of a thing can be asked for at once")
                .defineInRange("most", 9999, 1, 1_000_000);
        MAKING_DEPTH = b.comment("How many things may be made one from the other for what was asked for")
                .defineInRange("depth", 16, 1, 64);
        MAKING_STEPS = b.comment("Steps that one plan can have")
                .defineInRange("steps", 128, 1, 4096);
        MAKING_TRIES = b.comment("How many ways a plan may try before it settles for the first that it finds. It thinks beside the game and does not hold it up")
                .defineInRange("tries", 20_000, 1, 10_000_000);
        MAKING_AHEAD = b.comment("For how many pieces of work the ingredients may lie with one maker at once")
                .defineInRange("ahead", 16, 1, 1024);
        MAKING_PATIENCE = b.comment("Ticks without any news from a maker after which a job says so")
                .defineInRange("patience", 1200, 20, 1_728_000);
        b.pop().push("golem");
        GOLEM_DEEDS_PER_VIS = b.comment("Steps, blocks dug and blocks placed by a program that cost a Lunar Mind golem one vis. 0 makes them free")
                .defineInRange("deeds_per_vis", 20, 0, 1_000_000);
        GOLEM_VIS_FLOOR = b.comment("Such a golem waits while vis is at or below this share of the aura's natural vis")
                .defineInRange("vis_floor", 0.25, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    private Config() {
    }
}
