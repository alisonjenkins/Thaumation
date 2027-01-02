package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.Item;
import thaumation.Config;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;

/** {@code thaumation.storm}: what the storm that the mind was introduced to holds, and what it can make. */
public final class StormApi extends Voice {
    private static final int MOST_FOUND = 64;
    private static final int MOST_SENT = 1024;
    private static final int LOOKED_AT_PER_TICK = 2048;

    StormApi(IComputerSystem computer) {
        super(computer, "storm");
    }

    /** All of that item, whatever else is special about it. */
    @LuaFunction(mainThread = true)
    public final Object[] count(String item) throws LuaException {
        Item wanted = Names.item(item);
        return tell(() -> new Object[] {Tally.of(vault()).count(wanted)});
    }

    @LuaFunction(mainThread = true)
    public final Object[] total() {
        return tell(() -> new Object[] {vault().total()});
    }

    @LuaFunction(mainThread = true)
    public final Object[] limits() {
        return tell(() -> {
            Vault<ItemKey> vault = vault();
            return new Object[] {Map.of("kinds", vault.usedKinds(), "items", vault.usedItems(),
                    "mostKinds", vault.limits().kinds(), "mostItems", vault.limits().items())};
        });
    }

    /** Those of which there is most come first. A second answer says whether there are more kinds than are told. */
    @LuaFunction
    public final MethodResult find(Optional<Map<?, ?>> what) throws LuaException {
        Filter filter = Filter.of(speaker.level(), what.orElse(Map.of()));
        return think(new Search(filter));
    }

    /** Asks the storm to have something made, and answers with a job once it knows how. */
    @LuaFunction
    public final MethodResult make(String item, Optional<Integer> amount) throws LuaException {
        Item wanted = Names.item(item);
        Request request = new Request(this, wanted, Names.amount(amount.orElse(1), Config.MAKING_MOST.get()));
        return think(request, answer -> answer[0] == null ? answer : new Object[] {request.new Handle()});
    }

    /** Sends things to what stands at a Spout of that name, and waits until they are there. Answers how many were, and why not all. */
    @LuaFunction
    public final MethodResult send(String item, int amount, String spout) throws LuaException {
        Item wanted = Names.item(item);
        return think(new Sending(speaker, wanted, Names.amount(amount, MOST_SENT), spout));
    }

    private Vault<ItemKey> vault() throws Refusal {
        return speaker.storm().contents().vault();
    }

    /** Goes through a storm a part at a time. */
    private final class Search implements Thought {
        private record Match(ItemKey key, String id, long count) {
        }

        private final Filter filter;
        private final List<Match> found = new ArrayList<>();
        private List<Vault.Entry<ItemKey>> entries;
        private int next;

        private Search(Filter filter) {
            this.filter = filter;
        }

        @Override
        public Object[] ponder() throws Refusal {
            Tally tally = Tally.of(vault());
            if (entries == null) {
                entries = tally.entries();
            }
            int last = Math.min(entries.size(), next + LOOKED_AT_PER_TICK);
            for (; next < last; next++) {
                Vault.Entry<ItemKey> entry = entries.get(next);
                String id = Names.of(entry.key());
                if (entry.count() <= 0 || !filter.fits(id)) {
                    continue;
                }
                if (filter.aspect() != null) {
                    AspectList aspects = tally.aspects(speaker.level(), entry.key());
                    if (aspects == null) {
                        return null;
                    }
                    if (aspects.amountOf(filter.aspect()) == 0) {
                        continue;
                    }
                }
                found.add(new Match(entry.key(), id, entry.count()));
            }
            return next < entries.size() ? null : told();
        }

        private Object[] told() {
            found.sort(Comparator.comparingLong(Match::count).reversed());
            List<Map<String, Object>> list = found.stream().limit(MOST_FOUND).map(match -> {
                Map<String, Object> told = new HashMap<>();
                told.put("name", match.id);
                told.put("displayName", match.key.toStack(1).getHoverName().getString());
                told.put("count", match.count);
                return told;
            }).toList();
            return new Object[] {list, found.size() > MOST_FOUND};
        }
    }
}
