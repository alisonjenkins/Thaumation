package net.minecraft.nbt;

public class NbtOps implements com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> {
    public <U> U convertTo(com.mojang.serialization.DynamicOps<U> a0, net.minecraft.nbt.Tag a1) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.lang.Number> getNumberValue(net.minecraft.nbt.Tag a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.lang.String> getStringValue(net.minecraft.nbt.Tag a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.util.stream.Stream<com.mojang.datafixers.util.Pair<net.minecraft.nbt.Tag, net.minecraft.nbt.Tag>>> getMapValues(net.minecraft.nbt.Tag a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<java.util.stream.Stream<net.minecraft.nbt.Tag>> getStream(net.minecraft.nbt.Tag a0) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<net.minecraft.nbt.Tag> mergeToList(net.minecraft.nbt.Tag a0, java.util.List<net.minecraft.nbt.Tag> a1) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<net.minecraft.nbt.Tag> mergeToList(net.minecraft.nbt.Tag a0, net.minecraft.nbt.Tag a1) { throw new AssertionError(); }
    public com.mojang.serialization.DataResult<net.minecraft.nbt.Tag> mergeToMap(net.minecraft.nbt.Tag a0, net.minecraft.nbt.Tag a1, net.minecraft.nbt.Tag a2) { throw new AssertionError(); }
    public net.minecraft.nbt.Tag createList(java.util.stream.Stream<net.minecraft.nbt.Tag> a0) { throw new AssertionError(); }
    public net.minecraft.nbt.Tag createMap(java.util.stream.Stream<com.mojang.datafixers.util.Pair<net.minecraft.nbt.Tag, net.minecraft.nbt.Tag>> a0) { throw new AssertionError(); }
    public net.minecraft.nbt.Tag createNumeric(java.lang.Number a0) { throw new AssertionError(); }
    public net.minecraft.nbt.Tag createString(java.lang.String a0) { throw new AssertionError(); }
    public net.minecraft.nbt.Tag empty() { throw new AssertionError(); }
    public net.minecraft.nbt.Tag remove(net.minecraft.nbt.Tag a0, java.lang.String a1) { throw new AssertionError(); }
    public static net.minecraft.nbt.NbtOps INSTANCE;
}
