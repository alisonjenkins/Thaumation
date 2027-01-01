package thaumation.menu;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;

/** The stored kinds are not slots: the client names a kind by its id, and the server does all the moving. */
public final class EddyMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 138;
    private static final int HOTBAR_Y = INVENTORY_Y + 58;
    private static final int COLUMNS = 9;

    private final Player player;
    @Nullable
    private final EddyHeartBlockEntity storm;

    private final Map<Integer, Long> amounts = new LinkedHashMap<>();
    private Vault.Limits limits = new Vault.Limits(0, 0);
    private long total;
    private int revision = -1;

    public EddyMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(Thaumation.EDDY_MENU.get(), containerId);
        player = inventory.player;
        storm = player.level().getBlockEntity(pos) instanceof EddyHeartBlockEntity found ? found : null;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < COLUMNS; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, HOTBAR_Y));
        }
    }

    public void act(EddyActionPayload.Action action, int id) {
        if (storm == null) {
            return;
        }
        switch (action) {
            case TAKE_STACK -> takeToCursor(id, Integer.MAX_VALUE);
            case TAKE_ONE -> takeToCursor(id, 1);
            case TAKE_TO_INVENTORY -> takeToInventory(id);
            case STORE_STACK -> store(getCarried().getCount());
            case STORE_ONE -> store(1);
        }
        broadcastChanges();
    }

    private void takeToCursor(int id, int amount) {
        if (getCarried().isEmpty()) {
            setCarried(storm.extract(id, amount));
        }
    }

    /** Finds out what fits before taking, as a storm over its limits would not take the rest back. */
    private void takeToInventory(int id) {
        ItemStack offered = storm.contents().extract(id, Integer.MAX_VALUE, true);
        int before = offered.getCount();
        if (before > 0) {
            moveItemStackTo(offered, 0, slots.size(), true);
            storm.extract(id, before - offered.getCount());
        }
    }

    private void store(int amount) {
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            return;
        }
        ItemStack offered = carried.copyWithCount(amount);
        int stored = amount - insert(offered).getCount();
        setCarried(stored == carried.getCount() ? ItemStack.EMPTY : carried.copyWithCount(carried.getCount() - stored));
    }

    private ItemStack insert(ItemStack stack) {
        ItemStack rest = storm.insert(stack);
        if (!rest.isEmpty()) {
            player.displayClientMessage(storm.whyFull(rest), true);
        }
        return rest;
    }

    /** Only the server moves anything, so the client never shows a move that the storm then refuses. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (storm != null && !player.level().isClientSide && slot.hasItem()) {
            slot.setByPlayer(insert(slot.getItem()));
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return storm != null && Container.stillValidBlockEntity(storm, player);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (storm == null || !(player instanceof ServerPlayer to)) {
            return;
        }
        Vault<ItemKey> vault = storm.contents().vault();
        if (revision == vault.revision() && limits.equals(vault.limits())) {
            return;
        }
        Map<Integer, Long> changed = new LinkedHashMap<>();
        for (Vault.Entry<ItemKey> e : vault.entries()) {
            if (!Long.valueOf(e.count()).equals(amounts.get(e.id()))) {
                changed.put(e.id(), e.count());
            }
        }
        for (int id : amounts.keySet()) {
            if (vault.key(id) == null) {
                changed.put(id, 0L);
            }
        }
        revision = vault.revision();
        EddyAmountsPayload payload = new EddyAmountsPayload(containerId, vault.limits().kinds(), vault.limits().items(), vault.total(), changed);
        receive(payload);
        PacketDistributor.sendToPlayer(to, payload);
    }

    void receive(EddyAmountsPayload payload) {
        limits = new Vault.Limits(payload.kindLimit(), payload.itemLimit());
        total = payload.total();
        payload.amounts().forEach((id, amount) -> {
            if (amount == 0) {
                amounts.remove(id);
            } else {
                amounts.put(id, amount);
            }
        });
        if (player.level().isClientSide) {
            revision++;
        }
    }

    @Nullable
    public EddyHeartBlockEntity storm() {
        return storm;
    }

    /** How much of each kind there is, by id. */
    public Map<Integer, Long> amounts() {
        return Collections.unmodifiableMap(amounts);
    }

    public Vault.Limits limits() {
        return limits;
    }

    public long total() {
        return total;
    }

    /** Changes whenever {@link #amounts} does. */
    public int revision() {
        return revision;
    }
}
