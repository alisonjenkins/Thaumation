package thaumation.zephyr;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.storage.ItemKey;

/** Carries items between one player and the chests near one dish. It holds none of them. */
public final class Breeze {
    static final int MOST_DRIFTS = 8;

    private final ServerPlayer player;
    private final Surroundings surroundings;
    private final BlockPos dish;
    private final Set<Drift> drifts = new LinkedHashSet<>();
    private boolean still = true;

    private record Opened(Chest chest, IItemHandler contents) {
    }

    public Breeze(ServerPlayer player, BlockPos dish) {
        this.player = player;
        this.dish = dish;
        this.surroundings = new Surroundings(player, dish);
    }

    /** True if there are more chests than it can know. */
    public boolean tooMany() {
        return surroundings.tooMany();
    }

    public Map<ItemKey, Long> tally() {
        Map<ItemKey, Long> tally = new LinkedHashMap<>();
        for (Opened opened : open()) {
            for (int slot = 0; slot < opened.contents.getSlots(); slot++) {
                ItemStack there = opened.contents.getStackInSlot(slot);
                if (!there.isEmpty()) {
                    tally.merge(ItemKey.of(there), (long) there.getCount(), Long::sum);
                }
            }
        }
        return tally;
    }

    /** At most a stack, from the nearest chests first. */
    public ItemStack fetch(ItemStack kind, int amount, boolean simulate) {
        int wanted = Math.min(amount, kind.getMaxStackSize());
        int have = 0;
        for (Opened opened : open()) {
            IItemHandler contents = opened.contents;
            for (int slot = 0; slot < contents.getSlots() && have < wanted; slot++) {
                if (!ItemStack.isSameItemSameComponents(contents.getStackInSlot(slot), kind)) {
                    continue;
                }
                ItemStack taken = contents.extractItem(slot, wanted - have, simulate);
                if (ItemStack.isSameItemSameComponents(taken, kind) && taken.getCount() <= wanted - have) {
                    have += taken.getCount();
                    if (!simulate && !taken.isEmpty()) {
                        show(opened.chest, kind, false);
                    }
                } else if (!simulate && !taken.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(ItemHandlerHelper.insertItem(contents, taken, false));
                }
            }
        }
        return have == 0 ? ItemStack.EMPTY : kind.copyWithCount(have);
    }

    /** Only chests that hold this kind already are given more of it. Returns what found no place. */
    public ItemStack putAway(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (Opened opened : open()) {
            if (rest.isEmpty()) {
                break;
            }
            if (holds(opened.contents, stack)) {
                int before = rest.getCount();
                rest = ItemHandlerHelper.insertItemStacked(opened.contents, rest, false);
                if (rest.getCount() < before) {
                    show(opened.chest, stack, true);
                }
            }
        }
        return rest;
    }

    private void show(Chest chest, ItemStack kind, boolean toChest) {
        if (drifts.size() < MOST_DRIFTS) {
            drifts.add(Drift.of(chest, kind, toChest));
        }
    }

    /** Lets everyone near see what was carried since the last time. The air also stirs when the dish is first used. */
    public void stir() {
        if (still || !drifts.isEmpty()) {
            still = false;
            PacketDistributor.sendToPlayersTrackingChunk(player.serverLevel(), new ChunkPos(dish), new StirPayload(dish, carried()));
        }
    }

    public List<Drift> carried() {
        List<Drift> carried = List.copyOf(drifts);
        drifts.clear();
        return carried;
    }

    private static boolean holds(IItemHandler contents, ItemStack kind) {
        for (int slot = 0; slot < contents.getSlots(); slot++) {
            if (ItemStack.isSameItemSameComponents(contents.getStackInSlot(slot), kind)) {
                return true;
            }
        }
        return false;
    }

    /** Two places can lead to the same contents, which then count once. */
    private List<Opened> open() {
        List<Opened> open = new ArrayList<>();
        Set<IItemHandler> seen = new HashSet<>();
        for (Chest chest : surroundings.chests()) {
            IItemHandler contents = chest.contents(player.level());
            if (contents != null && seen.add(contents)) {
                open.add(new Opened(chest, contents));
            }
        }
        return open;
    }
}
