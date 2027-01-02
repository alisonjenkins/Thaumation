package net.minecraft.world.item;

public final class ItemStack implements net.minecraft.core.component.DataComponentHolder, net.neoforged.neoforge.common.MutableDataComponentHolder, net.neoforged.neoforge.common.extensions.IItemStackExtension {
    public <T> T remove(net.minecraft.core.component.DataComponentType<? extends T> a0) { throw new AssertionError(); }
    public <T> T set(net.minecraft.core.component.DataComponentType<? super T> a0, T a1) { throw new AssertionError(); }
    public ItemStack(net.minecraft.world.level.ItemLike a0) { }
    public boolean hasFoil() { throw new AssertionError(); }
    public boolean is(net.minecraft.core.Holder<net.minecraft.world.item.Item> a0) { throw new AssertionError(); }
    public boolean is(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> a0) { throw new AssertionError(); }
    public boolean is(net.minecraft.world.item.Item a0) { throw new AssertionError(); }
    public boolean isComponentsPatchEmpty() { throw new AssertionError(); }
    public boolean isCorrectToolForDrops(net.minecraft.world.level.block.state.BlockState a0) { throw new AssertionError(); }
    public boolean isEmpty() { throw new AssertionError(); }
    public boolean isItemEnabled(net.minecraft.world.flag.FeatureFlagSet a0) { throw new AssertionError(); }
    public int getCount() { throw new AssertionError(); }
    public int getMaxStackSize() { throw new AssertionError(); }
    public java.util.Optional<net.minecraft.world.inventory.tooltip.TooltipComponent> getTooltipImage() { throw new AssertionError(); }
    public net.minecraft.core.Holder<net.minecraft.world.item.Item> getItemHolder() { throw new AssertionError(); }
    public net.minecraft.core.component.DataComponentMap getComponents() { throw new AssertionError(); }
    public net.minecraft.nbt.Tag save(net.minecraft.core.HolderLookup.Provider a0) { throw new AssertionError(); }
    public net.minecraft.nbt.Tag saveOptional(net.minecraft.core.HolderLookup.Provider a0) { throw new AssertionError(); }
    public net.minecraft.network.chat.Component getHoverName() { throw new AssertionError(); }
    public net.minecraft.world.item.Item getItem() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack copy() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack copyWithCount(int a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack split(int a0) { throw new AssertionError(); }
    public static boolean isSameItemSameComponents(net.minecraft.world.item.ItemStack a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
    public static boolean listMatches(java.util.List<net.minecraft.world.item.ItemStack> a0, java.util.List<net.minecraft.world.item.ItemStack> a1) { throw new AssertionError(); }
    public static boolean matches(net.minecraft.world.item.ItemStack a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
    public static com.mojang.serialization.Codec<net.minecraft.world.item.ItemStack> SINGLE_ITEM_CODEC;
    public static int hashItemAndComponents(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public static int hashStackList(java.util.List<net.minecraft.world.item.ItemStack> a0) { throw new AssertionError(); }
    public static java.util.Optional<net.minecraft.world.item.ItemStack> parse(net.minecraft.core.HolderLookup.Provider a0, net.minecraft.nbt.Tag a1) { throw new AssertionError(); }
    public static net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, net.minecraft.world.item.ItemStack> OPTIONAL_STREAM_CODEC;
    public static net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, net.minecraft.world.item.ItemStack> STREAM_CODEC;
    public static net.minecraft.world.item.ItemStack EMPTY;
    public static net.minecraft.world.item.ItemStack parseOptional(net.minecraft.core.HolderLookup.Provider a0, net.minecraft.nbt.CompoundTag a1) { throw new AssertionError(); }
    public void applyComponents(net.minecraft.core.component.DataComponentMap a0) { throw new AssertionError(); }
    public void applyComponents(net.minecraft.core.component.DataComponentPatch a0) { throw new AssertionError(); }
    public void consume(int a0, net.minecraft.world.entity.LivingEntity a1) { throw new AssertionError(); }
    public void grow(int a0) { throw new AssertionError(); }
    public void shrink(int a0) { throw new AssertionError(); }
}
