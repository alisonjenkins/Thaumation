package thaumation.zephyr;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import thaumation.Thaumation;

/** Keeps nothing. On the client it remembers for a moment what the moving air carries, so that it can be drawn. */
public final class ZephyrBlockEntity extends BlockEntity {
    public static final int DRIFT_TICKS = 16;
    private static final int TICKS_APART = 2;
    private static final int STIRRED_TICKS = 25;
    private static final int MOST_AT_ONCE = 24;

    private final List<Seen> seen = new ArrayList<>();
    private long stirredUntil = Long.MIN_VALUE;

    /** A drift and the game time at which it sets out. */
    public record Seen(Drift drift, long start) {
    }

    public ZephyrBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.ZEPHYR_ENTITY.get(), pos, state);
    }

    void stir(List<Drift> drifts) {
        long now = level.getGameTime();
        stirredUntil = now + STIRRED_TICKS;
        seen();
        for (int i = 0; i < drifts.size() && seen.size() < MOST_AT_ONCE; i++) {
            seen.add(new Seen(drifts.get(i), now + (long) i * TICKS_APART));
        }
    }

    public boolean stirred() {
        return level != null && level.getGameTime() < stirredUntil;
    }

    public List<Seen> seen() {
        seen.removeIf(one -> level.getGameTime() > one.start + DRIFT_TICKS);
        return seen;
    }
}
