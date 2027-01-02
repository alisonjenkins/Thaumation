package thaumation.oven;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import thaumation.zephyr.Chest;

/** Where things leave an Oven: into the container before its mouth, or onto the floor if there is none. */
record Mouth(Level level, BlockPos fire, Direction front) {
    private static final double BEFORE_IT = 1.7;
    private static final double HOP = 0.12;

    /** Null if what is there cannot be used just now. Whoever finds nothing at all there has the floor. */
    private sealed interface Way {
    }

    private record Into(IItemHandler items) implements Way {
    }

    private enum Other implements Way {
        FLOOR, SHUT
    }

    private Way way() {
        BlockPos pos = fire.relative(front, 2);
        if (!level.isLoaded(pos)) {
            return Other.SHUT;
        }
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, front.getOpposite());
        if (items == null) {
            return Other.FLOOR;
        }
        return Chest.at(level, pos, state -> !state.isAir()) == null ? Other.SHUT : new Into(items);
    }

    /** Whether all of these together can leave now. */
    boolean takes(List<ItemStack> stacks) {
        Way way = way();
        if (!(way instanceof Into into)) {
            return way == Other.FLOOR;
        }
        ItemStack[] put = new ItemStack[into.items().getSlots()];
        for (ItemStack stack : stacks) {
            if (!fits(into.items(), put, stack)) {
                return false;
            }
        }
        return true;
    }

    /** A handler only tells of one stack at a time, so what is thought to lie in a slot already is asked for along with the rest. */
    private static boolean fits(IItemHandler items, ItemStack[] put, ItemStack stack) {
        int left = stack.getCount();
        for (int pass = 0; pass < 2; pass++) {
            for (int slot = 0; slot < put.length && left > 0; slot++) {
                ItemStack before = put[slot];
                boolean used = before != null || !items.getStackInSlot(slot).isEmpty();
                if (used != (pass == 0) || before != null && !ItemStack.isSameItemSameComponents(before, stack)) {
                    continue;
                }
                int already = before == null ? 0 : before.getCount();
                int room = already + left - items.insertItem(slot, stack.copyWithCount(already + left), true).getCount() - already;
                if (room > 0) {
                    put[slot] = stack.copyWithCount(already + room);
                    left -= room;
                }
            }
        }
        return left == 0;
    }

    /** Returns what could not leave. */
    List<ItemStack> send(List<ItemStack> stacks) {
        Way way = way();
        if (way == Other.SHUT) {
            return stacks;
        }
        List<ItemStack> rest = new ArrayList<>();
        for (ItemStack stack : stacks) {
            ItemStack left = ItemStack.EMPTY;
            if (way instanceof Into into) {
                left = ItemHandlerHelper.insertItemStacked(into.items(), stack.copy(), false);
            } else {
                drop(stack.copy());
            }
            if (!left.isEmpty()) {
                rest.add(left);
            }
        }
        return rest;
    }

    void drop(ItemStack stack) {
        Vec3 at = at();
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack);
        item.setDeltaMovement(hop());
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    /** Moves what was thrown in round to the front. */
    void hand(ItemEntity item) {
        Vec3 at = at();
        item.teleportTo(at.x, at.y, at.z);
        item.setDeltaMovement(hop());
    }

    private Vec3 at() {
        return Vec3.atCenterOf(fire).add(front.getStepX() * BEFORE_IT, -0.25, front.getStepZ() * BEFORE_IT);
    }

    private Vec3 hop() {
        return new Vec3(front.getStepX() * HOP, 0.15, front.getStepZ() * HOP);
    }
}
