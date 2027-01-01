package net.minecraft.core.component;

public interface DataComponentHolder extends net.neoforged.neoforge.common.extensions.IDataComponentHolderExtension {
    default public <T> T get(net.minecraft.core.component.DataComponentType<? extends T> a0) { throw new AssertionError(); }
    default public <T> T getOrDefault(net.minecraft.core.component.DataComponentType<? extends T> a0, T a1) { throw new AssertionError(); }
    default public boolean has(net.minecraft.core.component.DataComponentType<?> a0) { throw new AssertionError(); }
}
