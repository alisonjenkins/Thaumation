package thaumation.zephyr;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import thaumation.storage.ItemKey;

/** One item seen on its way between a chest and the dish. It is only for show. */
public record Drift(BlockPos chest, ItemKey look, boolean toChest) {
    private static final Set<DataComponentType<?>> LOOKS = Set.of(DataComponents.DYED_COLOR, DataComponents.POTION_CONTENTS,
            DataComponents.CUSTOM_MODEL_DATA, DataComponents.PROFILE, DataComponents.BANNER_PATTERNS, DataComponents.ENCHANTMENTS);

    public static final StreamCodec<RegistryFriendlyByteBuf, Drift> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, Drift::chest,
            ItemStack.STREAM_CODEC.map(ItemKey::of, key -> key.toStack(1)), Drift::look,
            ByteBufCodecs.BOOL, Drift::toChest,
            Drift::new);

    static Drift of(Chest chest, ItemStack kind, boolean toChest) {
        return new Drift(chest.pos(), look(kind), toChest);
    }

    /** Everyone close by is told, so it says how the item looks and not what is in it or what it is called. */
    public static ItemKey look(ItemStack kind) {
        ItemStack look = new ItemStack(kind.getItem());
        for (TypedDataComponent<?> component : kind.getComponents()) {
            if (isLook(component.type())) {
                copy(component, look);
            }
        }
        return ItemKey.of(look);
    }

    private static boolean isLook(DataComponentType<?> type) {
        ResourceLocation id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
        return LOOKS.contains(type) || id != null && id.getNamespace().equals("thaumaturge");
    }

    private static <T> void copy(TypedDataComponent<T> component, ItemStack to) {
        to.set(component.type(), component.value());
    }
}
