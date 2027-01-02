package thaumation.stream;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import thaumation.Config;
import thaumation.storage.ItemKey;

/** For what stands at a Spout, whatever its Sigil names. The Spout has to act for whoever asked, and may open no more than it ever may. */
public final class SpoutDelivery extends Delivery {
    private final BlockPos spout;
    private final UUID by;
    private final Supplier<ItemKey> kind;
    private final int most;
    private final BooleanSupplier wanted;

    /** @param kind what to send, found out when it sets out, or null if there is none */
    public SpoutDelivery(BlockPos spout, UUID by, Supplier<ItemKey> kind, int most, BooleanSupplier wanted) {
        this.spout = spout.immutable();
        this.by = by;
        this.kind = kind;
        this.most = most;
        this.wanted = wanted;
    }

    @Override
    protected boolean isWanted() {
        return wanted.getAsBoolean();
    }

    @Override
    protected boolean isReady(ServerLevel level, Streams streams) {
        SpoutBlockEntity there = streams.spout(level, spout);
        return there == null || there.work().isRested(streams.clock());
    }

    @Override
    @Nullable
    protected Traffic.Journey<ItemKey, BlockPos> setOut(ServerLevel level, Streams streams) {
        ItemKey key = kind.get();
        if (key == null) {
            fail("the storm has none to give");
            return null;
        }
        SpoutBlockEntity there = open(level, streams, key);
        if (there == null) {
            return null;
        }
        Web.Way<BlockPos> way = streams.web().way(spout);
        if (way == null) {
            fail("no stream reaches the Spout");
            return null;
        }
        var journey = there.work().post(streams, way, key, most);
        if (journey == null) {
            fail("there is no room at the Spout");
        } else {
            there.work().restUntil(streams.clock() + Config.SPOUT_QUICK.get());
        }
        return journey;
    }

    @Override
    protected int receive(ServerLevel level, Streams streams, ItemKey key, int count) {
        SpoutBlockEntity there = open(level, streams, key);
        int taken = there == null ? 0 : Room.insert(there.target().items(), key, count);
        if (taken < count) {
            fail("there is no room at the Spout");
        }
        return taken;
    }

    /** Null, and the reason told, if it may not bring this there. */
    @Nullable
    private SpoutBlockEntity open(ServerLevel level, Streams streams, ItemKey key) {
        SpoutBlockEntity there = streams.spout(level, spout);
        String why = there == null ? "the Spout is gone"
                : !there.actsFor(by) ? "the Spout acts for somebody else"
                : there.sigil() != null && !there.sigil().brings() ? "the Sigil in the Spout is not one that brings things"
                : there.target() == null ? "there is nothing at the Spout to put things in"
                : !there.mayOpen(level, there.target(), streams.clock()) ? "the Spout may not open what it stands at"
                : there.target().smeltsOnly() && !streams.traits(key).smelts() ? "that would only burn there" : null;
        if (why != null) {
            fail(why);
        }
        return why == null ? there : null;
    }
}
