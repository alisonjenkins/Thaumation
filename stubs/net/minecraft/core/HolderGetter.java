package net.minecraft.core;

public interface HolderGetter<T> {
    public abstract java.util.Optional<net.minecraft.core.Holder.Reference<T>> get(net.minecraft.resources.ResourceKey<T> a0);
}
