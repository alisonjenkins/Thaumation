package net.minecraft.core;

public interface HolderLookup<T> extends net.minecraft.core.HolderGetter<T> {
    public interface Provider extends net.neoforged.neoforge.common.extensions.IHolderLookupProviderExtension {
        default public <V> net.minecraft.resources.RegistryOps<V> createSerializationContext(com.mojang.serialization.DynamicOps<V> a0) { throw new AssertionError(); }
    }
    public interface RegistryLookup<T> extends net.minecraft.core.HolderLookup<T>, net.minecraft.core.HolderOwner<T> {
    }
}
