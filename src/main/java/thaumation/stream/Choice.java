package thaumation.stream;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import thaumation.storage.ItemKey;

/** What a Spout has been told by name: exactly one item, or everything that holds an aspect. */
public record Choice(@Nullable ItemKey item, @Nullable Holder<IAspect> aspect) {
    public static Choice of(ItemKey item) {
        return new Choice(item, null);
    }

    public static Choice of(Holder<IAspect> aspect) {
        return new Choice(null, aspect);
    }

    public boolean names(ItemKey key, AspectList aspects) {
        return item != null ? item.equals(key) : aspects.amountOf(aspect) > 0;
    }

    CompoundTag save(HolderLookup.Provider registries) {
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag tag = new CompoundTag();
        if (item != null) {
            ItemStack.SINGLE_ITEM_CODEC.encodeStart(ops, item.toStack(1)).result().ifPresent(saved -> tag.put("item", saved));
        } else {
            Aspects.HOLDER_CODEC.encodeStart(ops, aspect).result().ifPresent(saved -> tag.put("aspect", saved));
        }
        return tag;
    }

    static Optional<Choice> load(CompoundTag tag, HolderLookup.Provider registries) {
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        return tag.contains("item")
                ? ItemStack.SINGLE_ITEM_CODEC.parse(ops, tag.get("item")).result().map(stack -> of(ItemKey.of(stack)))
                : Optional.ofNullable(tag.get("aspect")).flatMap(saved -> Aspects.HOLDER_CODEC.parse(ops, saved).result()).map(Choice::of);
    }
}
