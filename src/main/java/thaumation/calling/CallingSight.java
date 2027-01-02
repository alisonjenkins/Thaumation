package thaumation.calling;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/** What a player who is near knows of a Calling. */
public final class CallingSight {
    private static final int MOST_EVENTS = 32;

    private final Queue<CallingEventPayload> events = new ArrayDeque<>();
    @Nullable
    private CallingPayload now;
    private long since;

    void receive(CallingPayload payload, long gameTime) {
        now = payload.underWay() ? payload : null;
        since = gameTime;
    }

    void receive(CallingEventPayload event) {
        if (events.size() < MOST_EVENTS) {
            events.add(event);
        }
    }

    /** The next thing that has happened and was not yet shown. */
    @Nullable
    public CallingEventPayload next() {
        return events.poll();
    }

    /** Null while nobody calls. */
    @Nullable
    public CallingPayload now() {
        return now;
    }

    public List<BlockPos> pulled() {
        return now == null ? List.of() : now.pulls().stream().map(CallingPayload.Pull::mooring).toList();
    }

    /** From 1 when a pull begins to 0 when the Mooring slips. */
    public float left(CallingPayload.Pull pull, double gameTime) {
        return (float) Math.clamp((pull.left() - (gameTime - since)) / Math.max(1, pull.window()), 0, 1);
    }
}
