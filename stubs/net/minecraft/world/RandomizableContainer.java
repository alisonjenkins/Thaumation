package net.minecraft.world;

public interface RandomizableContainer extends net.minecraft.world.Container {
    public abstract net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> getLootTable();
}
