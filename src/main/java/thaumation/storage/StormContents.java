package thaumation.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** The stored items, plus saved entries this game can't read, which are kept and written back. */
public final class StormContents {
    /** Bounds the save and the sync. About twice the item count of a large modpack. */
    public static final int MAX_KINDS = 1 << 16;

    private static final String ITEMS = "items";
    private static final String ITEM = "item";
    private static final String COUNT = "n";

    private final Vault<ItemKey> vault;
    private final List<CompoundTag> unreadable = new ArrayList<>();

    public StormContents(Supplier<Vault.Limits> limits) {
        vault = new Vault<>(limits);
    }

    public Vault<ItemKey> vault() {
        return vault;
    }

    public int unreadableKinds() {
        return unreadable.size();
    }

    public boolean isEmpty() {
        return vault.isEmpty() && unreadable.isEmpty();
    }

    /** Returns what did not fit. Refuses an item that could not be saved, as it would vanish later. */
    public ItemStack insert(ItemStack stack, boolean simulate, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemKey key = ItemKey.of(stack);
        if (!vault.contains(key) && encode(key, registries).isEmpty()) {
            return stack;
        }
        int accepted = (int) vault.insert(key, stack.getCount(), simulate);
        return accepted == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - accepted);
    }

    /** Takes at most one full stack of the kind with that id. */
    public ItemStack extract(int id, int amount, boolean simulate) {
        ItemKey key = vault.key(id);
        if (key == null) {
            return ItemStack.EMPTY;
        }
        int taken = (int) vault.extract(id, Math.min(amount, key.maxStackSize()), simulate);
        return taken == 0 ? ItemStack.EMPTY : key.toStack(taken);
    }

    public void clear() {
        vault.clear();
        unreadable.clear();
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Vault.Entry<ItemKey> e : vault.entries()) {
            CompoundTag saved = new CompoundTag();
            saved.put(ITEM, encode(e.key(), registries)
                    .orElseThrow(() -> new IllegalStateException("stored item can no longer be saved: " + e.key().shared())));
            saved.putLong(COUNT, e.count());
            list.add(saved);
        }
        list.addAll(unreadable);
        if (!list.isEmpty()) {
            tag.put(ITEMS, list);
        }
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        clear();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ListTag list = tag.getList(ITEMS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag saved = list.getCompound(i);
            ItemStack.SINGLE_ITEM_CODEC.parse(ops, saved.get(ITEM)).result().ifPresentOrElse(
                    stack -> vault.restore(ItemKey.of(stack), saved.getLong(COUNT)),
                    () -> unreadable.add(saved.copy()));
        }
    }

    private static Optional<Tag> encode(ItemKey key, HolderLookup.Provider registries) {
        return ItemStack.SINGLE_ITEM_CODEC
                .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), key.shared())
                .result();
    }
}
