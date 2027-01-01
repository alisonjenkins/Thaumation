package net.minecraft.core;

public interface HolderLookup<T> extends net.minecraft.core.HolderGetter<T> {
    public interface Provider extends net.neoforged.neoforge.common.extensions.IHolderLookupProviderExtension {
        default public <T> net.minecraft.core.HolderLookup.RegistryLookup<T> lookupOrThrow(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends T>> a0) { throw new AssertionError(); }
        default public <V> net.minecraft.resources.RegistryOps<V> createSerializationContext(com.mojang.serialization.DynamicOps<V> a0) { throw new AssertionError(); }
    }
    public interface RegistryLookup<T> extends net.minecraft.core.HolderLookup<T>, net.minecraft.core.HolderOwner<T> {
    }
}
