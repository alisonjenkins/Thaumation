package net.minecraft.core.component;

public interface DataComponentMap extends java.lang.Iterable<net.minecraft.core.component.TypedDataComponent<?>> {
    default public <T> T getOrDefault(net.minecraft.core.component.DataComponentType<? extends T> a0, T a1) { throw new AssertionError(); }
    default public java.util.Iterator<net.minecraft.core.component.TypedDataComponent<?>> iterator() { throw new AssertionError(); }
    public static class Builder implements net.neoforged.neoforge.common.extensions.IDataComponentMapBuilderExtensions {
        public <T> net.minecraft.core.component.DataComponentMap.Builder set(net.minecraft.core.component.DataComponentType<T> a0, T a1) { throw new AssertionError(); }
    }
}
