package net.minecraft.world.item;

public class Item implements net.minecraft.world.flag.FeatureElement, net.minecraft.world.level.ItemLike, net.neoforged.neoforge.common.extensions.IItemExtension {
    public Item(net.minecraft.world.item.Item.Properties a0) { }
    public boolean canFitInsideContainerItems() { throw new AssertionError(); }
    public boolean isRepairable(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public net.minecraft.network.chat.Component getDescription() { throw new AssertionError(); }
    public void appendHoverText(net.minecraft.world.item.ItemStack a0, net.minecraft.world.item.Item.TooltipContext a1, java.util.List<net.minecraft.network.chat.Component> a2, net.minecraft.world.item.TooltipFlag a3) { throw new AssertionError(); }
    public static class Properties implements net.neoforged.neoforge.common.extensions.IItemPropertiesExtensions {
        public Properties() { }
        public net.minecraft.world.item.Item.Properties stacksTo(int a0) { throw new AssertionError(); }
    }
    public interface TooltipContext {
    }
}
