package thaumation.menu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;
import thaumation.storage.KindPacker;
import thaumation.zephyr.Breeze;

/** Shows what is in the chests close by. They can change at any time, so it looks again while it is open. */
public final class ZephyrMenu extends SearchMenu {
    public static final int INVENTORY_Y = 155;
    private static final int GRID_X = 44;
    private static final int GRID_Y = 97;
    private static final int RESULT_X = 134;
    private static final int RESULT_Y = 115;
    public static final int GRID_SLOT = INVENTORY_SLOTS;
    public static final int RESULT_SLOT = GRID_SLOT + Workbench.WIDTH * Workbench.WIDTH;
    private static final int TICKS_BETWEEN_LOOKS = 20;

    private final ContainerLevelAccess access;
    /** Null on the client. */
    @Nullable
    private final Breeze breeze;
    private final Workbench workbench;

    private final Map<ItemKey, Integer> ids = new HashMap<>();
    private final Map<Integer, ItemStack> shown = new LinkedHashMap<>();
    private int nextId;
    private int ticksUntilLook;
    private boolean toldTooMany;
    private int revision;

    public ZephyrMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(Thaumation.ZEPHYR_MENU.get(), containerId, inventory, INVENTORY_Y);
        access = ContainerLevelAccess.create(player.level(), pos);
        breeze = player instanceof ServerPlayer server ? new Breeze(server, pos) : null;
        workbench = new Workbench(this, player, breeze);
        for (int i = 0; i < workbench.grid.getContainerSize(); i++) {
            addSlot(new Slot(workbench.grid, i, GRID_X + i % Workbench.WIDTH * 18, GRID_Y + i / Workbench.WIDTH * 18));
        }
        addSlot(workbench.resultSlot(RESULT_X, RESULT_Y));
    }

    @Override
    public void slotsChanged(Container container) {
        workbench.changed();
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != workbench.result;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < GRID_SLOT) {
            return super.quickMoveStack(player, index);
        }
        if (breeze != null && slots.get(index).hasItem()) {
            ticksUntilLook = 0;
            if (index == RESULT_SLOT) {
                makeAStack(slots.get(index));
            } else {
                clear(slots.get(index));
            }
        }
        return ItemStack.EMPTY;
    }

    /** Stops before it makes something that the player has no room for. */
    private void makeAStack(Slot result) {
        ItemStack kind = result.getItem().copy();
        int made = 0;
        while (made + kind.getCount() <= Math.max(kind.getCount(), kind.getMaxStackSize())
                && ItemStack.matches(result.getItem(), kind) && leftOver(kind) == 0) {
            ItemStack taken = result.safeTake(kind.getCount(), kind.getCount(), player);
            made += taken.getCount();
            moveItemStackTo(taken, 0, INVENTORY_SLOTS, true);
            if (!taken.isEmpty()) {
                player.getInventory().placeItemBackInInventory(taken);
            }
        }
    }

    /** What would be laid out for a recipe, from the chests, the player and the grid itself. */
    public Layout plan(ResourceLocation recipe) {
        Map<ItemKey, Long> have = new LinkedHashMap<>();
        if (breeze != null) {
            have.putAll(breeze.tally());
        } else {
            shown.forEach((id, kind) -> have.put(ItemKey.of(kind), amounts().getOrDefault(id, 0L)));
        }
        slots.subList(0, RESULT_SLOT).stream().map(Slot::getItem).filter(there -> !there.isEmpty())
                .forEach(there -> have.merge(ItemKey.of(there), (long) there.getCount(), Long::sum));
        return player.level().getRecipeManager().byKey(recipe)
                .map(holder -> holder.value() instanceof CraftingRecipe crafting ? Layout.of(crafting, have, player.level()) : null)
                .orElse(Layout.UNKNOWN);
    }

    /** Moves nothing unless the whole recipe can be laid out and the grid can be cleared for it. */
    void layOut(ResourceLocation recipe) {
        List<ItemStack> places = breeze == null ? List.of() : plan(recipe).places();
        if (places.isEmpty()) {
            return;
        }
        ticksUntilLook = 0;
        List<Slot> grid = slots.subList(GRID_SLOT, RESULT_SLOT);
        workbench.arrange(() -> {
            grid.stream().filter(Slot::hasItem).forEach(this::clear);
            if (grid.stream().noneMatch(Slot::hasItem)) {
                for (int i = 0; i < places.size(); i++) {
                    if (!places.get(i).isEmpty()) {
                        grid.get(i).set(bring(places.get(i)));
                    }
                }
            }
        });
        broadcastChanges();
    }

    /** One of a kind, from the chests if they have it and else from the player. */
    private ItemStack bring(ItemStack kind) {
        ItemStack fetched = breeze.fetch(kind, 1, false);
        for (int i = 0; fetched.isEmpty() && i < INVENTORY_SLOTS; i++) {
            if (ItemStack.isSameItemSameComponents(slots.get(i).getItem(), kind)) {
                fetched = slots.get(i).remove(1);
            }
        }
        return fetched;
    }

    private void clear(Slot slot) {
        ItemStack rest = breeze.putAway(slot.getItem());
        moveItemStackTo(rest, 0, INVENTORY_SLOTS, false);
        slot.setByPlayer(rest);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (breeze != null) {
            clearContainer(player, workbench.grid);
        }
    }

    @Override
    protected boolean ready() {
        return breeze != null;
    }

    @Override
    protected ItemStack take(int id, int amount, boolean simulate) {
        ItemStack kind = shown.get(id);
        ticksUntilLook = 0;
        return kind == null ? ItemStack.EMPTY : breeze.fetch(kind, amount, simulate);
    }

    @Override
    protected ItemStack store(ItemStack stack) {
        ticksUntilLook = 0;
        ItemStack rest = breeze.putAway(stack);
        if (!rest.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.thaumation.zephyr.no_place", rest.getHoverName()), true);
        }
        return rest;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, Thaumation.ZEPHYR.get());
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (breeze != null && ticksUntilLook-- <= 0) {
            ticksUntilLook = TICKS_BETWEEN_LOOKS;
            look((ServerPlayer) player);
        }
        if (breeze != null) {
            breeze.stir();
        }
    }

    private void look(ServerPlayer to) {
        Map<Integer, Long> now = new LinkedHashMap<>();
        List<KindPacker.Kind> added = new ArrayList<>();
        breeze.tally().forEach((key, amount) -> {
            int id = ids.computeIfAbsent(key, k -> {
                added.add(new KindPacker.Kind(nextId, k.toStack(1)));
                return nextId++;
            });
            now.put(id, amount);
        });
        Map<Integer, Long> changed = changesTo(now);
        if (!changed.isEmpty()) {
            added.forEach(kind -> shown.put(kind.id(), kind.stack()));
            ids.values().removeIf(id -> !now.containsKey(id));
            change(changed);
            for (byte[] part : KindPacker.pack(added, to.registryAccess())) {
                PacketDistributor.sendToPlayer(to, new ZephyrKindsPayload(containerId, changed, part));
                changed = Map.of();
            }
        }
        if (breeze.tooMany() && !toldTooMany) {
            toldTooMany = true;
            to.displayClientMessage(Component.translatable("message.thaumation.zephyr.too_many"), true);
        }
    }

    void receive(ZephyrKindsPayload payload) {
        KindPacker.unpack(payload.added(), player.registryAccess(), kind -> shown.put(kind.id(), kind.stack()));
        change(payload.amounts());
        revision++;
    }

    @Override
    protected void gone(int id) {
        shown.remove(id);
    }

    @Override
    public Map<Integer, ItemStack> shown() {
        return Collections.unmodifiableMap(shown);
    }

    @Override
    public int shownRevision() {
        return revision;
    }
}
