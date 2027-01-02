package thaumation.stream;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import thaumation.storage.ItemKey;

/** Up to a stack that somebody asked the streams for by name. It waits for its turn, and then travels as all else does. */
public abstract class Delivery {
    private int sent;
    private int arrived;
    private boolean waits = true;
    private boolean over;
    private String trouble;

    /** Whether whoever asked still wants it, before it has set out. */
    protected abstract boolean isWanted();

    /** False while the place it goes to has to rest. */
    protected boolean isReady(ServerLevel level, Streams streams) {
        return true;
    }

    /** Called when its turn has come. What it sends home is done with once it has left. Null if nothing can set out, once {@link #fail} was told why. */
    @Nullable
    protected abstract Traffic.Journey<ItemKey, BlockPos> setOut(ServerLevel level, Streams streams);

    /** Hands over what has come, and returns how many were taken. The rest goes home. */
    protected abstract int receive(ServerLevel level, Streams streams, ItemKey key, int count);

    protected final void fail(String why) {
        if (trouble == null) {
            trouble = why;
        }
    }

    /** How many have set out. */
    public final int sent() {
        return sent;
    }

    public final int arrived() {
        return arrived;
    }

    public final boolean waits() {
        return waits;
    }

    public final boolean isOver() {
        return over;
    }

    /** Why not all of it arrived, or null. */
    @Nullable
    public final String trouble() {
        return trouble;
    }

    final void left(int count) {
        waits = false;
        sent = count;
    }

    final void end(int count) {
        waits = false;
        over = true;
        arrived = count;
    }
}
