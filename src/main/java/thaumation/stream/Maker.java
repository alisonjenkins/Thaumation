package thaumation.stream;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import thaumation.making.Craft;
import thaumation.storage.ItemKey;

/** A device that says itself what it makes, and takes all kinds at its one way in. */
public interface Maker {
    /** Equal as long as {@link #crafts} would give the same answer. */
    Object setting(ServerLevel level);

    List<Craft<ItemKey, BlockPos>> crafts(ServerLevel level, BlockPos maker);

    /** How many runs may lie in it at once without one ingredient keeping out another. */
    int mostInside(Craft<ItemKey, BlockPos> craft);

    /** Takes back up to {@code most} of an ingredient that it has not worked with. Returns how many. */
    int recall(ItemStack kind, int most);

    /** The one place that it is known by, whichever part of it is asked. */
    BlockPos getBlockPos();

    boolean working();

    /** It knows what it was shown, but not for the one it belongs to. */
    default boolean forbidden() {
        return false;
    }

    /** What it is doing, or what keeps it from working. */
    Component tells();

    /** What its Spout's screen says instead of asking what it makes. */
    Component teaches();
}
