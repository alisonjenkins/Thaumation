package net.minecraft.core.registries;

public class BuiltInRegistries {
    public static net.minecraft.core.DefaultedRegistry<net.minecraft.world.entity.EntityType<?>> ENTITY_TYPE;
    public static net.minecraft.core.DefaultedRegistry<net.minecraft.world.item.Item> ITEM;
    public static net.minecraft.core.DefaultedRegistry<net.minecraft.world.level.block.Block> BLOCK;
    public static net.minecraft.core.Registry<net.minecraft.core.component.DataComponentType<?>> DATA_COMPONENT_TYPE;
    public static net.minecraft.core.Registry<net.minecraft.world.item.crafting.RecipeType<?>> RECIPE_TYPE;
    public static net.minecraft.core.Registry<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITY_TYPE;
}
