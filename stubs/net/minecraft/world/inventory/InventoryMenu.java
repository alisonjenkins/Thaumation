package net.minecraft.world.inventory;

public class InventoryMenu extends net.minecraft.world.inventory.RecipeBookMenu<net.minecraft.world.item.crafting.CraftingInput, net.minecraft.world.item.crafting.CraftingRecipe> {
    public InventoryMenu(net.minecraft.world.entity.player.Inventory a0, boolean a1, net.minecraft.world.entity.player.Player a2) { super((net.minecraft.world.inventory.MenuType) null, (int) 0); }
    public boolean stillValid(net.minecraft.world.entity.player.Player a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player a0, int a1) { throw new AssertionError(); }
    public static net.minecraft.resources.ResourceLocation BLOCK_ATLAS;
}
