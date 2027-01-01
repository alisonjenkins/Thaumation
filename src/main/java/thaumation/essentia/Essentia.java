package thaumation.essentia;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaTransfer;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaItemStorage;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What every block of ours that drinks essentia does the same way. */
public final class Essentia {
    /** How hard our blocks pull, the same as a jar with a label. */
    public static final int PULL = 128;

    private Essentia() {
    }

    /** Draws one essentia through each side of {@code pos} that {@code drinker} receives on. */
    public static void draw(Level level, BlockPos pos, IEssentiaConduit drinker, Predicate<Holder<IAspect>> wanted) {
        for (Direction side : Direction.values()) {
            if (drinker.receivesOn(side)) {
                draw(level, pos, side, drinker, wanted);
            }
        }
    }

    public static void draw(Level level, BlockPos pos, Direction side, IEssentiaConduit drinker, Predicate<Holder<IAspect>> wanted) {
        BlockPos next = pos.relative(side);
        if (!level.isLoaded(next)) {
            return;
        }
        Direction theirs = side.getOpposite();
        IEssentiaConduit from = EssentiaAccess.conduit(level, next, theirs);
        if (from == null || !from.connectsOn(theirs) || from.pull(theirs).strength() >= PULL || from.pullThreshold() > PULL) {
            return;
        }
        Holder<IAspect> offered = from.heldAspect(theirs);
        if (offered != null && wanted.test(offered)) {
            EssentiaTransfer.transfer(from, theirs, drinker, side, offered, 1, false);
        }
    }

    /** What a phial or jar item holds, or null for any other item. {@code one} must be a single item. */
    @Nullable
    public static IEssentiaItemStorage vessel(ItemStack one) {
        return one.isEmpty() ? null : one.getCapability(EssentiaCapabilities.ITEM_STORAGE);
    }

    /** Changes one item of the stack in {@code hand} into {@code with}. */
    public static void replaceOne(Player player, InteractionHand hand, ItemStack stack, ItemStack with) {
        if (stack.getCount() == 1) {
            player.setItemInHand(hand, with);
        } else {
            stack.shrink(1);
            player.getInventory().placeItemBackInInventory(with);
        }
    }
}
