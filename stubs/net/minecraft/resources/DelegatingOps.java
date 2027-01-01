package net.minecraft.resources;

public abstract class DelegatingOps<T> implements com.mojang.serialization.DynamicOps<T> {
    public <U> U convertTo(com.mojang.serialization.DynamicOps<U> a0, T a1) { throw new AssertionError(); }
    public T createList(java.util.stream.Stream<T> a0) { throw new AssertionError(); }
    public T createMap(java.util.Map<T, T> a0) { throw new AssertionError(); }
    public T createMap(java.util.stream.Stream<com.mojang.datafixers.util.Pair<T, T>> a0) { throw new AssertionError(); }
    public T createNumeric(java.lang.Number a0) { throw new AssertionError(); }
    public T createString(java.lang.String a0) { throw new AssertionError(); }
    public T empty() { throw new AssertionError(); }
    public T remove(T a0, java.lang.String a1) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<T> mergeToList(T a0, T a1) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<T> mergeToList(T a0, java.util.List<T> a1) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<T> mergeToMap(T a0, T a1, T a2) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.lang.Number> getNumberValue(T a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.lang.String> getStringValue(T a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.util.stream.Stream<T>> getStream(T a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.util.stream.Stream<com.mojang.datafixers.util.Pair<T, T>>> getMapValues(T a0) { throw new AssertionError(); }
}
