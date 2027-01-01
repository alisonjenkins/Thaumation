package net.minecraft.util;

public interface StringRepresentable {
    public abstract java.lang.String getSerializedName();
    public static <E extends java.lang.Enum<E> & net.minecraft.util.StringRepresentable> net.minecraft.util.StringRepresentable.EnumCodec<E> fromEnum(java.util.function.Supplier<E[]> a0) { throw new AssertionError(); }
    public static class EnumCodec<E extends java.lang.Enum<E> & net.minecraft.util.StringRepresentable> extends net.minecraft.util.StringRepresentable.StringRepresentableCodec<E> {
        public E byName(java.lang.String a0) { throw new AssertionError(); }
        public E byName(java.lang.String a0, E a1) { throw new AssertionError(); }
    }
    public static class StringRepresentableCodec<S extends net.minecraft.util.StringRepresentable> implements com.mojang.serialization.Codec<S> {
        public <T> com.mojang.serialization.DataResult<T> encode(S a0, com.mojang.serialization.DynamicOps<T> a1, T a2) { throw new AssertionError(); }
        public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<S, T>> decode(com.mojang.serialization.DynamicOps<T> a0, T a1) { throw new AssertionError(); }
    }
}
