package net.minecraft.core.component;

public interface DataComponentType<T> {
    public static class Builder<T> {
        public net.minecraft.core.component.DataComponentType.Builder<T> networkSynchronized(net.minecraft.network.codec.StreamCodec<? super net.minecraft.network.RegistryFriendlyByteBuf, T> a0) { throw new AssertionError(); }
        public net.minecraft.core.component.DataComponentType.Builder<T> persistent(com.mojang.serialization.Codec<T> a0) { throw new AssertionError(); }
    }
}
