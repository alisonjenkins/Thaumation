package net.minecraft.world.level.block.state;

public abstract class StateHolder<O, S> {
    public <T extends java.lang.Comparable<T>, V extends T> S setValue(net.minecraft.world.level.block.state.properties.Property<T> a0, V a1) { throw new AssertionError(); }
    public <T extends java.lang.Comparable<T>> T getValue(net.minecraft.world.level.block.state.properties.Property<T> a0) { throw new AssertionError(); }
}
