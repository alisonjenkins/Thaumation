package thaumation.lunar;

import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import thaumation.Lore;
import thaumation.storage.ItemKey;
import thaumation.stream.Choice;
import thaumation.stream.Sigil;
import thaumation.stream.SpoutBlockEntity;
import thaumation.stream.Streams;
import thaumation.stream.Wait;

/** {@code thaumation.spouts}: the Spouts of the storm that have a name and act for whoever introduced the mind. */
public final class SpoutApi extends Voice {
    private static final int MOST_TOLD = 64;

    SpoutApi(IComputerSystem computer) {
        super(computer, "spouts");
    }

    /** A second answer says how many more have no name yet. */
    @LuaFunction(mainThread = true)
    public final Object[] list() {
        return tell(() -> {
            List<SpoutBlockEntity> own = own(speaker);
            List<Spout> named = own.stream().filter(spout -> spout.name() != null).limit(MOST_TOLD).map(Spout::new).toList();
            return new Object[] {named, own.stream().filter(spout -> spout.name() == null).count()};
        });
    }

    @LuaFunction(mainThread = true)
    public final Object[] find(String name) {
        return tell(() -> {
            return new Object[] {new Spout(called(speaker, name))};
        });
    }

    static SpoutBlockEntity called(Speaker speaker, String name) throws Refusal {
        List<SpoutBlockEntity> called = own(speaker).stream().filter(spout -> isCalled(spout, name)).toList();
        if (called.isEmpty()) {
            throw new Refusal("no Spout of yours is called " + name);
        }
        if (called.size() > 1) {
            throw new Refusal("more than one Spout is called " + name);
        }
        return called.getFirst();
    }

    private static boolean isCalled(SpoutBlockEntity spout, String name) {
        Component called = spout.name();
        return called != null && called.getString().equals(name);
    }

    private static Streams streams(Speaker speaker) throws Refusal {
        speaker.knowing(Lore.SPOUTS, "how Spouts work");
        return speaker.storm().streams();
    }

    private static List<SpoutBlockEntity> own(Speaker speaker) throws Refusal {
        Introduction introduction = speaker.introduction();
        return streams(speaker).spouts(speaker.level()).stream().filter(spout -> spout.actsFor(introduction.by())).toList();
    }

    /** One item by its full name, or an aspect: {@code {name = "minecraft:wheat"}} or {@code {aspect = "herba"}}, or a list of such. */
    private static List<Choice> choices(ServerLevel level, Map<?, ?> table) throws LuaException {
        if (table.isEmpty()) {
            return List.of();
        }
        if (!table.containsKey(1.0)) {
            return List.of(choice(level, table));
        }
        if (table.size() > SpoutBlockEntity.MAX_CHOICES) {
            throw new LuaException("A Spout can be told no more than " + SpoutBlockEntity.MAX_CHOICES + " names");
        }
        List<Choice> all = new ArrayList<>();
        for (int i = 1; i <= table.size(); i++) {
            if (!(table.get((double) i) instanceof Map<?, ?> one)) {
                throw new LuaException("Expected a list of names and aspects");
            }
            Choice choice = choice(level, one);
            if (!all.contains(choice)) {
                all.add(choice);
            }
        }
        return List.copyOf(all);
    }

    private static Choice choice(ServerLevel level, Map<?, ?> table) throws LuaException {
        Filter filter = Filter.of(level, table);
        if ((filter.name() == null) == (filter.aspect() == null)) {
            throw new LuaException("A Spout is told either a name or an aspect at a time");
        }
        return filter.name() == null ? Choice.of(filter.aspect()) : Choice.of(plain(Names.item(filter.name())));
    }

    private static ItemKey plain(Item item) {
        return ItemKey.of(new ItemStack(item));
    }

    /** One Spout, for as long as it stands there by that name. */
    public final class Spout {
        private final BlockPos pos;
        private final String name;

        private Spout(SpoutBlockEntity spout) {
            pos = spout.getBlockPos();
            name = spout.name().getString();
        }

        private SpoutBlockEntity get() throws Refusal {
            SpoutBlockEntity spout = streams(speaker).spout(speaker.level(), pos);
            if (spout == null || !isCalled(spout, name)) {
                throw new Refusal("the Spout is gone");
            }
            if (!spout.actsFor(speaker.introduction().by())) {
                throw new Refusal("the Spout acts for somebody else");
            }
            return spout;
        }

        private SpoutBlockEntity with(Sigil sigil, String called) throws Refusal {
            SpoutBlockEntity spout = get();
            if (spout.sigil() != sigil) {
                throw new Refusal(spout.sigil() == null ? "there is no Sigil in the Spout" : "the Spout does not have the Sigil of " + called);
            }
            return spout;
        }

        private static Object[] advise(SpoutBlockEntity spout, List<Choice> choices, int amount) throws Refusal {
            if (!spout.advise(choices, amount)) {
                throw new Refusal("the Spout has only just been told something else");
            }
            return new Object[] {true};
        }

        @LuaFunction
        public final String name() {
            return name;
        }

        /** Without an amount, as many as before. */
        @LuaFunction(mainThread = true)
        public final Object[] keep(String item, Optional<Integer> amount) throws LuaException {
            Item wanted = Names.item(item);
            int most = amount.isPresent() ? Names.amount(amount.get(), SpoutBlockEntity.MAX_AMOUNT) : 0;
            return tell(() -> {
                SpoutBlockEntity spout = with(Sigil.KEEP, "Keeping");
                // One that was shown by hand may be special in some way, and stays as it was shown.
                boolean same = spout.choices().size() == 1 && spout.choices().getFirst().item() != null
                        && spout.choices().getFirst().item().item() == wanted;
                return advise(spout, same ? spout.choices() : List.of(Choice.of(plain(wanted))), most == 0 ? spout.amount() : most);
            });
        }

        @LuaFunction(mainThread = true)
        public final Object[] welcome(Map<?, ?> what) throws LuaException {
            List<Choice> choices = choices(speaker.level(), what);
            if (choices.isEmpty()) {
                throw new LuaException("Say what is welcome, by name or by aspect");
            }
            return tell(() -> {
                SpoutBlockEntity spout = with(Sigil.WELCOME, "Welcome");
                return advise(spout, choices, spout.amount());
            });
        }

        /** An empty table stands for everything, as it does when nobody has named anything. */
        @LuaFunction(mainThread = true)
        public final Object[] draw(Map<?, ?> what) throws LuaException {
            List<Choice> choices = choices(speaker.level(), what);
            return tell(() -> {
                SpoutBlockEntity spout = with(Sigil.DRAW, "Drawing");
                return advise(spout, choices, spout.amount());
            });
        }

        @LuaFunction(mainThread = true)
        public final Object[] status() {
            return tell(() -> {
                SpoutBlockEntity spout = get();
                Map<String, Object> told = new HashMap<>();
                if (spout.sigil() != null) {
                    told.put("sigil", spout.sigil().getSerializedName());
                }
                if (spout.waitsFor() != Wait.NOTHING) {
                    told.put("waits", spout.waitsFor().name().toLowerCase(Locale.ROOT).replace('_', ' '));
                }
                if (spout.sigil() == Sigil.KEEP) {
                    told.put("amount", spout.amount());
                }
                told.put("named", spout.choices().stream().map(choice -> choice.item() != null
                        ? Map.of("name", Names.of(choice.item())) : Map.of("aspect", Names.of(choice.aspect()))).toList());
                return new Object[] {told};
            });
        }
    }
}
