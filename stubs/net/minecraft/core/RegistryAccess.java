package net.minecraft.core;

public interface RegistryAccess extends net.minecraft.core.HolderLookup.Provider {
    default public <E> net.minecraft.core.Registry<E> registryOrThrow(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends E>> a0) { throw new AssertionError(); }
    public interface Frozen extends net.minecraft.core.RegistryAccess {
    }
}
