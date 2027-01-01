package net.minecraft.core;

public interface Holder<T> extends net.neoforged.neoforge.common.extensions.IHolderExtension<T> {
    public abstract T value();
    public abstract boolean is(java.util.function.Predicate<net.minecraft.resources.ResourceKey<T>> a0);
    public abstract boolean is(net.minecraft.core.Holder<T> a0);
    public abstract boolean is(net.minecraft.resources.ResourceKey<T> a0);
    public abstract boolean is(net.minecraft.resources.ResourceLocation a0);
    public abstract boolean is(net.minecraft.tags.TagKey<T> a0);
    public abstract java.util.Optional<net.minecraft.resources.ResourceKey<T>> unwrapKey();
    public static class Reference<T> implements net.minecraft.core.Holder<T> {
        public T value() { throw new AssertionError(); }
        public boolean is(java.util.function.Predicate<net.minecraft.resources.ResourceKey<T>> a0) { throw new AssertionError(); }
        public boolean is(net.minecraft.core.Holder<T> a0) { throw new AssertionError(); }
        public boolean is(net.minecraft.resources.ResourceKey<T> a0) { throw new AssertionError(); }
        public boolean is(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
        public boolean is(net.minecraft.tags.TagKey<T> a0) { throw new AssertionError(); }
        public java.util.Optional<net.minecraft.resources.ResourceKey<T>> unwrapKey() { throw new AssertionError(); }
    }
}
