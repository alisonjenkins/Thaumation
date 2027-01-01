package net.minecraft.core;

public interface DefaultedRegistry<T> extends net.minecraft.core.Registry<T> {
    public abstract net.minecraft.resources.ResourceLocation getKey(T a0);
}
