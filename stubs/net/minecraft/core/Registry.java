package net.minecraft.core;

public interface Registry<T> extends com.mojang.serialization.Keyable, net.minecraft.core.IdMap<T>, net.neoforged.neoforge.registries.IRegistryExtension<T> {
    public abstract T get(net.minecraft.resources.ResourceLocation a0);
}
