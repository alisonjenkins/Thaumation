package thaumation.lunar;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;
import thaumation.stream.Delivery;
import thaumation.stream.Streams;
import thaumation.stream.Traffic;
import thaumation.stream.Web;

/**
 * A golem stands still while the streams bring it something, or take what it holds. They find their way to where it
 * stood when its turn came. If it is not there any more or no longer waits, what was for it goes home.
 */
abstract class Errand implements Order.Deed {
    private static final double ARMS_LENGTH_SQUARED = 2 * 2;

    private final Speaker speaker;
    private LunarMind mind;
    private Haul haul;
    private Vault<ItemKey> vault;

    private Errand(Speaker speaker) {
        this.speaker = speaker;
    }

    abstract Haul begin(LunarMind mind) throws Refusal;

    @Override
    public final Object[] go(LunarMind mind) {
        mind.stance().hold();
        try {
            var heart = speaker.storm();
            if (haul == null) {
                this.mind = mind;
                vault = heart.contents().vault();
                haul = begin(mind);
            } else if (vault != heart.contents().vault()) {
                throw new Refusal("that was asked of another storm");
            }
            return haul.look(heart.streams());
        } catch (Refusal refusal) {
            return refusal.told();
        }
    }

    /** To the golem's hands or from them. */
    private abstract class Passing extends Delivery {
        @Override
        protected final boolean isWanted() {
            return mind.isAt(Errand.this);
        }

        @Override
        @Nullable
        protected final Traffic.Journey<ItemKey, BlockPos> setOut(ServerLevel level, Streams streams) {
            Web.Way<BlockPos> way = streams.wayTo(level, mind.stance().cell());
            if (way == null) {
                fail("no stream can reach the golem here");
                return null;
            }
            return setOut(level, streams, way);
        }

        abstract Traffic.Journey<ItemKey, BlockPos> setOut(ServerLevel level, Streams streams, Web.Way<BlockPos> way);
    }

    static final class Call extends Errand {
        private final Item item;
        private final int amount;

        Call(Speaker speaker, Item item, int amount) {
            super(speaker);
            this.item = item;
            this.amount = amount;
        }

        @Override
        Haul begin(LunarMind mind) throws Refusal {
            if (kind() == null) {
                throw new Refusal((Tally.of(vault()).count(item) == 0 ? "no " : "the storm has promised all its ") + Names.of(item));
            }
            return new Haul(amount, Bringing::new);
        }

        private ItemKey kind() {
            return Tally.of(vault()).most(vault(), item);
        }

        private final class Bringing extends Passing {
            private final int most;
            private BlockPos cell;

            private Bringing(int most) {
                this.most = most;
            }

            @Override
            Traffic.Journey<ItemKey, BlockPos> setOut(ServerLevel level, Streams streams, Web.Way<BlockPos> way) {
                ItemKey key = kind();
                if (key == null) {
                    fail("the storm has none to give");
                    return null;
                }
                cell = way.end();
                int room = mind().hands().room(key.toStack(1)) - streams.onTheWay(cell);
                int count = Math.min(Math.min(room, most), key.maxStackSize());
                if (count <= 0) {
                    fail("the golem's hands are full");
                    return null;
                }
                return streams.post(key, count, way, cell);
            }

            @Override
            protected int receive(ServerLevel level, Streams streams, ItemKey key, int count) {
                if (!isWanted() || mind().body().distanceToSqr(cell.getBottomCenter()) > ARMS_LENGTH_SQUARED) {
                    fail("the golem is not where it was");
                    return 0;
                }
                int taken = count - mind().hands().hold(key.toStack(count)).getCount();
                if (taken < count) {
                    fail("the golem's hands are full");
                }
                return taken;
            }
        }
    }

    /** All that it holds, hand by hand. It is free to go as soon as the last of it has left. */
    static final class SendHome extends Errand {
        SendHome(Speaker speaker) {
            super(speaker);
        }

        @Override
        Haul begin(LunarMind mind) throws Refusal {
            int held = mind.hands().contents().stream().mapToInt(ItemStack::getCount).sum();
            if (held == 0) {
                throw new Refusal("the golem holds nothing");
            }
            return new Haul(held, most -> new Taking());
        }

        private final class Taking extends Passing {
            @Override
            Traffic.Journey<ItemKey, BlockPos> setOut(ServerLevel level, Streams streams, Web.Way<BlockPos> way) {
                ItemStack held = mind().hands().contents().stream().filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
                if (held.isEmpty()) {
                    fail("the golem holds nothing");
                    return null;
                }
                var journey = streams.bringHome(level, ItemKey.of(held), held.getCount(), way, mind().hands()::release);
                if (journey == null) {
                    fail("the storm has no room for it");
                }
                return journey;
            }

            @Override
            protected int receive(ServerLevel level, Streams streams, ItemKey key, int count) {
                return 0;
            }
        }
    }

    final LunarMind mind() {
        return mind;
    }

    final Vault<ItemKey> vault() {
        return vault;
    }
}
