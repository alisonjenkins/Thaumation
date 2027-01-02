package thaumation.menu;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A menu over more kinds of item than there is room for slots. The kinds are not slots: the client
 * names a kind by its id, and the server does all the moving.
 */
public abstract class SearchMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 8;
    private static final int HOTBAR_BELOW = 58;
    private static final int COLUMNS = 9;
    /** The player's own slots come first, with the hotbar last. */
    protected static final int INVENTORY_SLOTS = 4 * COLUMNS;

    protected final Player player;
    private final Map<Integer, Long> amounts = new LinkedHashMap<>();

    protected SearchMenu(MenuType<?> type, int containerId, Inventory inventory, int inventoryY) {
        super(type, containerId);
        player = inventory.player;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + column, INVENTORY_X + column * 18, inventoryY + row * 18));
            }
        }
        for (int column = 0; column < COLUMNS; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, inventoryY + HOTBAR_BELOW));
        }
    }

    /** False if there is nothing to take from or to store in. */
    protected abstract boolean ready();

    /** At most a stack of the kind. A caller that simulates gets what it would be given. */
    protected abstract ItemStack take(int id, int amount, boolean simulate);

    /** Stores what it can, tells the player why if that is not all, and returns the rest. */
    protected abstract ItemStack store(ItemStack stack);

    /** One of each kind, by id. May hold kinds that {@link #amounts} does not. */
    public abstract Map<Integer, ItemStack> shown();

    /** Changes whenever {@link #shown} or {@link #amounts} does. */
    public abstract int shownRevision();

    /** One of each kind that can be made on request, by an id of its own. */
    public Map<Integer, ItemStack> makeable() {
        return Map.of();
    }

    /** Whether it lies somewhere else and has to be sent for. */
    public final boolean elsewhere(int id) {
        return id < SearchActionPayload.NO_KIND;
    }

    protected void sendFor(int id, int amount) {
    }

    public final void act(SearchActionPayload.Action action, int id) {
        if (!ready()) {
            return;
        }
        switch (action) {
            case TAKE_STACK, TAKE_TO_INVENTORY, TAKE_ONE -> {
                int amount = action == SearchActionPayload.Action.TAKE_ONE ? 1 : Integer.MAX_VALUE;
                if (elsewhere(id)) {
                    sendFor(id, amount);
                } else if (action == SearchActionPayload.Action.TAKE_TO_INVENTORY) {
                    takeToInventory(id, amount);
                } else {
                    takeToCursor(id, amount);
                }
            }
            case STORE_STACK -> storeCarried(getCarried().getCount());
            case STORE_ONE -> storeCarried(1);
        }
        broadcastChanges();
    }

    private void takeToCursor(int id, int amount) {
        if (getCarried().isEmpty()) {
            setCarried(take(id, amount, false));
        }
    }

    /** Finds out what fits before taking, as the rest might not be taken back. */
    protected final void takeToInventory(int id, int amount) {
        ItemStack offered = take(id, amount, true);
        int fits = offered.getCount() - leftOver(offered);
        if (fits > 0) {
            ItemStack taken = take(id, fits, false);
            moveItemStackTo(taken, 0, INVENTORY_SLOTS, true);
            if (!taken.isEmpty()) {
                player.getInventory().placeItemBackInInventory(taken);
            }
        }
    }

    /** How much of a stack the player has no room for. */
    protected final int leftOver(ItemStack offered) {
        int left = offered.getCount();
        for (int i = 0; i < INVENTORY_SLOTS && left > 0; i++) {
            ItemStack there = slots.get(i).getItem();
            if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, offered)) {
                left -= Math.max(0, offered.getMaxStackSize() - there.getCount());
            }
        }
        return Math.max(0, left);
    }

    private void storeCarried(int amount) {
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            return;
        }
        ItemStack offered = carried.copyWithCount(amount);
        int stored = amount - store(offered).getCount();
        setCarried(stored == carried.getCount() ? ItemStack.EMPTY : carried.copyWithCount(carried.getCount() - stored));
    }

    /** Only the server moves anything, so the client never shows a move that the server then refuses. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (ready() && !player.level().isClientSide && slot.hasItem()) {
            slot.setByPlayer(store(slot.getItem()));
        }
        return ItemStack.EMPTY;
    }

    /** Zero means that the kind is gone. */
    protected final void change(Map<Integer, Long> changed) {
        changed.forEach((id, amount) -> {
            if (amount == 0) {
                amounts.remove(id);
                gone(id);
            } else {
                amounts.put(id, amount);
            }
        });
    }

    protected void gone(int id) {
    }

    /** What to send to turn the known {@link #amounts} into these. */
    protected final Map<Integer, Long> changesTo(Map<Integer, Long> now) {
        Map<Integer, Long> changed = new LinkedHashMap<>();
        now.forEach((id, amount) -> {
            if (!amount.equals(amounts.get(id))) {
                changed.put(id, amount);
            }
        });
        amounts.keySet().stream().filter(id -> !now.containsKey(id)).forEach(id -> changed.put(id, 0L));
        return changed;
    }

    /** How much of each kind there is, by id. */
    public final Map<Integer, Long> amounts() {
        return Collections.unmodifiableMap(amounts);
    }
}
