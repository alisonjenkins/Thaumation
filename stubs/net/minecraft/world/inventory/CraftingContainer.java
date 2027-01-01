package net.minecraft.world.inventory;

public interface CraftingContainer extends net.minecraft.world.Container, net.minecraft.world.inventory.StackedContentsCompatible {
    default public net.minecraft.world.item.crafting.CraftingInput asCraftInput() { throw new AssertionError(); }
}
