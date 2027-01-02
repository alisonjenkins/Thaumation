package thaumation.stream;

import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import thaumation.storage.ItemKey;

/** So many of one item, as a player shows a Spout what goes into a device and what comes out. */
public record Portion(ItemKey item, int count) {
    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ItemStack.SINGLE_ITEM_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), item.toStack(1)).result()
                .ifPresent(saved -> tag.put("item", saved));
        tag.putInt("count", count);
        return tag;
    }

    static Optional<Portion> load(CompoundTag tag, HolderLookup.Provider registries) {
        return ItemStack.SINGLE_ITEM_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("item")).result()
                .map(stack -> new Portion(ItemKey.of(stack), Math.clamp(tag.getInt("count"), 1, SpoutBlockEntity.MAX_PORTION)));
    }
}
