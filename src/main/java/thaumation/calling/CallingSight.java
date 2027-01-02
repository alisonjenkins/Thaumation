package thaumation.calling;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import thaumation.block.EddyHeartBlockEntity;

/** What a player who is near knows of a Calling. */
public final class CallingSight {
    private static final int MOST_EVENTS = 32;

    private static final Set<EddyHeartBlockEntity> HEARD = Collections.newSetFromMap(new WeakHashMap<>());

    private final Queue<CallingEventPayload> events = new ArrayDeque<>();
    @Nullable
    private CallingPayload now;
    private long since;

    /** The storms that something has been heard of. Client thread only. */
    public static Set<EddyHeartBlockEntity> heard() {
        return HEARD;
    }

    static void receive(EddyHeartBlockEntity storm, CallingPayload payload) {
        HEARD.add(storm);
        storm.sight().receive(payload, storm.getLevel().getGameTime());
    }

    static void receive(EddyHeartBlockEntity storm, CallingEventPayload event) {
        HEARD.add(storm);
        storm.sight().receive(event);
    }

    private void receive(CallingPayload payload, long gameTime) {
        now = payload.underWay() ? payload : null;
        since = gameTime;
    }

    private void receive(CallingEventPayload event) {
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
