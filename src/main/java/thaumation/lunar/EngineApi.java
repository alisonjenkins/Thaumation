package thaumation.lunar;

import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.Nearby;
import thaumation.engine.EssentiaEngineBlockEntity;

/** {@code thaumation.engines}: the Engines that have a name and belong to whoever introduced the mind. */
public final class EngineApi extends Voice {
    private static final int REACH = 16;
    private static final int LOOK_AGAIN_TICKS = 20;
    private static final int MOST_TOLD = 64;

    /** Where the Engines were at the last look. Whether each is still there is asked anew. */
    private Set<BlockPos> places = Set.of();
    private long lookAgain;

    EngineApi(IComputerSystem computer) {
        super(computer, "engines");
    }

    /** The nearest first. A second answer says how many more have no name yet. */
    @LuaFunction(mainThread = true)
    public final Object[] list() {
        return tell(() -> {
            List<EssentiaEngineBlockEntity> own = own();
            List<Engine> named = own.stream().filter(engine -> engine.name() != null).limit(MOST_TOLD).map(Engine::new).toList();
            return new Object[] {named, own.stream().filter(engine -> engine.name() == null).count()};
        });
    }

    @LuaFunction(mainThread = true)
    public final Object[] find(String name) {
        return tell(() -> {
            List<EssentiaEngineBlockEntity> called = own().stream().filter(engine -> isCalled(engine, name)).toList();
            if (called.isEmpty()) {
                throw new Refusal("no Engine of yours is called " + name);
            }
            if (called.size() > 1) {
                throw new Refusal("more than one Engine is called " + name);
            }
            return new Object[] {new Engine(called.getFirst())};
        });
    }

    private static boolean isCalled(EssentiaEngineBlockEntity engine, String name) {
        Component called = engine.name();
        return called != null && called.getString().equals(name);
    }

    private List<EssentiaEngineBlockEntity> own() throws Refusal {
        Introduction introduction = speaker.introduction();
        EddyHeartBlockEntity storm = storm();
        look(storm);
        List<EssentiaEngineBlockEntity> own = new ArrayList<>();
        for (BlockPos pos : places) {
            if (speaker.level().isLoaded(pos) && speaker.level().getBlockEntity(pos) instanceof EssentiaEngineBlockEntity engine
                    && introduction.by().equals(engine.owner()) && reaches(storm, pos)) {
                own.add(engine);
            }
        }
        BlockPos here = speaker.place();
        own.sort(Comparator.comparingDouble(engine -> engine.getBlockPos().distSqr(here)));
        return own;
    }

    private void look(EddyHeartBlockEntity storm) {
        long now = speaker.level().getGameTime();
        if (now >= lookAgain || lookAgain > now + LOOK_AGAIN_TICKS) {
            lookAgain = now + LOOK_AGAIN_TICKS;
            places = new LinkedHashSet<>();
            add(speaker.place(), REACH);
            if (storm != null) {
                add(storm.getBlockPos(), storm.streamReach());
            }
        }
    }

    private void add(BlockPos middle, int reach) {
        Nearby.blockEntities(speaker.level(), middle, reach).stream()
                .filter(EssentiaEngineBlockEntity.class::isInstance).forEach(engine -> places.add(engine.getBlockPos()));
    }

    /** Null if it cannot be heard. The mind still knows what is near itself. */
    private EddyHeartBlockEntity storm() {
        try {
            return speaker.storm();
        } catch (Refusal deaf) {
            return null;
        }
    }

    private boolean reaches(EddyHeartBlockEntity storm, BlockPos pos) {
        return pos.closerThan(speaker.place(), REACH + 0.01) || storm != null && pos.closerThan(storm.getBlockPos(), storm.streamReach() + 0.01);
    }

    /** One Engine, for as long as it stands there by that name. */
    public final class Engine {
        private final BlockPos pos;
        private final String name;

        private Engine(EssentiaEngineBlockEntity engine) {
            pos = engine.getBlockPos();
            name = engine.name().getString();
        }

        private EssentiaEngineBlockEntity get() throws Refusal {
            Introduction introduction = speaker.introduction();
            if (!reaches(storm(), pos) || !speaker.level().isLoaded(pos)) {
                throw new Refusal("too far from the Engine");
            }
            if (!(speaker.level().getBlockEntity(pos) instanceof EssentiaEngineBlockEntity engine) || !isCalled(engine, name)) {
                throw new Refusal("the Engine is gone");
            }
            if (!introduction.by().equals(engine.owner())) {
                throw new Refusal("the Engine belongs to somebody else");
            }
            return engine;
        }

        @LuaFunction
        public final String name() {
            return name;
        }

        /** Takes back {@link #rest}. What else keeps the Engine from working still does. */
        @LuaFunction(mainThread = true)
        public final Object[] work() {
            return tell(() -> {
                get().unstill();
                return new Object[] {true};
            });
        }

        @LuaFunction(mainThread = true)
        public final Object[] rest() {
            return tell(() -> {
                if (!get().still()) {
                    throw new Refusal("somebody has just roused the Engine by hand");
                }
                return new Object[] {true};
            });
        }

        @LuaFunction(mainThread = true)
        public final Object[] status() {
            return tell(() -> {
                EssentiaEngineBlockEntity engine = get();
                Map<String, Object> told = new HashMap<>();
                told.put("state", engine.shownState().word());
                told.put("resting", engine.stilled());
                told.put("essentia", engine.amount());
                told.put("made", engine.done());
                if (engine.aspect() != null) {
                    told.put("aspect", Names.of(engine.aspect()));
                }
                if (!engine.result().isEmpty()) {
                    told.put("makes", Names.of(engine.result().getItem()));
                }
                return new Object[] {told};
            });
        }
    }
}
