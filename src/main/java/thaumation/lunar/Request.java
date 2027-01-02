package thaumation.lunar;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import thaumation.Lore;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.making.Job;
import thaumation.making.Plan;
import thaumation.storage.ItemKey;
import thaumation.stream.Making;

/** Something that a program wants made: first the plan, and then the work. */
final class Request implements Voice.Thought {
    /** So many of its jobs can be at work, so that players always find room for theirs. */
    private static final int MOST_JOBS = 4;
    /** A storm that goes away meanwhile never answers. */
    private static final int PATIENCE = 600;
    private static final int TICKS_BETWEEN_PLANS = 10;
    private static final int LOOK_TICKS = 10;

    /** What each mind is having made. It outlives the program, which could otherwise begin anew and ask for more. */
    private static final Map<Integer, Ledger> LEDGERS = new HashMap<>();

    private static final class Ledger {
        private final List<Work> works = new ArrayList<>();
        private long nextPlan;

        boolean isFull(Making making) {
            for (Iterator<Work> all = works.iterator(); all.hasNext();) {
                Work work = all.next();
                if (work.making != making || making.jobs().job(work.id) == null) {
                    all.remove();
                }
            }
            return works.size() >= MOST_JOBS;
        }
    }

    private record Work(Making making, int id) {
    }

    private final StormApi api;
    private final Item item;
    private final int amount;
    private GlobalPos storm;
    private long askedAt;
    private boolean asked;
    private Plan<ItemKey, BlockPos> plan;
    private int id;

    Request(StormApi api, Item item, int amount) {
        this.api = api;
        this.item = item;
        this.amount = amount;
    }

    static void forget() {
        LEDGERS.clear();
    }

    private Making making(EddyHeartBlockEntity heart) throws Refusal {
        api.speaker.knowing(Lore.GREATER_SIGILS, "the Sigil of Making");
        if (!heart.gyre()) {
            throw new Refusal("only a Gyre can have things made");
        }
        return heart.streams().making();
    }

    @Override
    public Object[] ponder() throws Refusal {
        EddyHeartBlockEntity heart = api.speaker.storm();
        Making making = making(heart);
        long now = api.speaker.level().getServer().getTickCount();
        Ledger ledger = LEDGERS.computeIfAbsent(api.speaker.number(), number -> new Ledger());
        if (!asked) {
            ItemKey key = makeable(making);
            if (ledger.isFull(making) || making.tooBusy()) {
                throw new Refusal("too much is being made already");
            }
            if (now >= ledger.nextPlan) {
                ledger.nextPlan = now + TICKS_BETWEEN_PLANS;
                asked = true;
                askedAt = now;
                storm = GlobalPos.of(api.speaker.level().dimension(), heart.getBlockPos());
                making.plan(api.speaker.level(), key, amount, found -> plan = found);
            }
            return null;
        }
        if (plan == null) {
            if (now - askedAt > PATIENCE) {
                throw new Refusal("the storm lost its train of thought");
            }
            return null;
        }
        switch (plan.outcome()) {
            case MISSING -> throw missing();
            case NO_WAY -> throw new Refusal("nothing that the storm knows makes " + Names.of(item));
            case TOO_LARGE -> throw new Refusal("it takes more steps than the storm can think of at once");
            default -> {
                Job<ItemKey, BlockPos> job = making.tooBusy() || ledger.isFull(making) ? null
                        : making.begin(plan, api.speaker.introduction().by(), null);
                if (job == null) {
                    throw new Refusal("the storm has come to need its things for something else");
                }
                id = job.id();
                ledger.works.add(new Work(making, id));
                return new Object[] {id};
            }
        }
    }

    private ItemKey makeable(Making making) throws Refusal {
        ItemKey plain = ItemKey.of(new ItemStack(item));
        List<ItemKey> fits = making.makeable().values().stream().filter(key -> key.item() == item).toList();
        if (fits.contains(plain)) {
            return plain;
        }
        if (fits.size() != 1) {
            throw new Refusal(fits.isEmpty() ? "nothing that the storm knows makes " + Names.of(item)
                    : "the storm knows more than one kind of " + Names.of(item));
        }
        return fits.getFirst();
    }

    private Refusal missing() {
        Map<String, Long> missing = new TreeMap<>();
        plan.missing().forEach((key, count) -> missing.merge(Names.of(key), count, Long::sum));
        return new Refusal("not enough " + String.join(", ", missing.keySet()), missing);
    }

    /** What the program gets to hold. */
    public final class Handle {
        /** "at work", "ending" once it is called off, "done", "called off" or "forgotten", and how many were made. */
        @LuaFunction(mainThread = true)
        public Object[] status() {
            return Voice.tell(() -> {
                Making making = storm().streams().making();
                Job<ItemKey, BlockPos> job = job(making);
                return job != null ? new Object[] {job.ending() ? "ending" : "at work", job.made()} : over(making);
            });
        }

        /** Until it is over. True if it was done. */
        @LuaFunction("wait")
        public MethodResult await() {
            return api.think(new Voice.Thought() {
                private int ticks;

                @Override
                public Object[] ponder() throws Refusal {
                    if (ticks++ % LOOK_TICKS != 0) {
                        return null;
                    }
                    Making making = storm().streams().making();
                    if (job(making) != null) {
                        return null;
                    }
                    Object[] over = over(making);
                    if (!"done".equals(over[0])) {
                        throw new Refusal((String) over[0]);
                    }
                    return new Object[] {true};
                }
            });
        }

        @LuaFunction(mainThread = true)
        public Object[] cancel() {
            return Voice.tell(() -> {
                Making making = storm().streams().making();
                Job<ItemKey, BlockPos> job = job(making);
                if (job == null) {
                    throw new Refusal((String) over(making)[0]);
                }
                if (!job.ending()) {
                    making.cancel(api.speaker.level(), job);
                }
                return new Object[] {true};
            });
        }

        private EddyHeartBlockEntity storm() throws Refusal {
            EddyHeartBlockEntity heart = api.speaker.storm();
            if (!heart.getBlockPos().equals(storm.pos())) {
                throw new Refusal("that was asked of another storm");
            }
            return heart;
        }

        private Job<ItemKey, BlockPos> job(Making making) {
            Job<ItemKey, BlockPos> job = making.jobs().job(id);
            return job != null && job.wanted().item() == item && job.amount() == amount ? job : null;
        }

        private Object[] over(Making making) {
            Boolean done = making.wasDone(id);
            return done == null ? new Object[] {"forgotten"} : done ? new Object[] {"done", amount} : new Object[] {"called off"};
        }
    }
}
