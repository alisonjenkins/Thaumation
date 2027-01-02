package net.minecraft.core;

public interface Registry<T> extends com.mojang.serialization.Keyable, net.minecraft.core.IdMap<T>, net.neoforged.neoforge.registries.IRegistryExtension<T> {
    default public T getOrThrow(net.minecraft.resources.ResourceKey<T> a0) { throw new AssertionError(); }
    default public java.util.Optional<T> getOptional(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public abstract T get(net.minecraft.resources.ResourceLocation a0);
    public abstract net.minecraft.resources.ResourceLocation getKey(T a0);
}
