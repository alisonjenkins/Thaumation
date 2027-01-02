package net.minecraft.world.level.block.state;

public class StateDefinition<O, S extends net.minecraft.world.level.block.state.StateHolder<O, S>> {
    public S any() { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.properties.Property<?> getProperty(java.lang.String a0) { throw new AssertionError(); }
    public static class Builder<O, S extends net.minecraft.world.level.block.state.StateHolder<O, S>> {
        public net.minecraft.world.level.block.state.StateDefinition.Builder<O, S> add(net.minecraft.world.level.block.state.properties.Property<?>... a0) { throw new AssertionError(); }
    }
}
