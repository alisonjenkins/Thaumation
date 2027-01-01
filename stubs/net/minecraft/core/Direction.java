package net.minecraft.core;

public enum Direction implements net.minecraft.util.StringRepresentable {
    DOWN, UP, NORTH, WEST, EAST;
    public java.lang.String getSerializedName() { throw new AssertionError(); }
    public net.minecraft.core.Direction getClockWise() { throw new AssertionError(); }
    public net.minecraft.core.Direction getCounterClockWise() { throw new AssertionError(); }
    public net.minecraft.core.Direction getOpposite() { throw new AssertionError(); }
    public net.minecraft.core.Vec3i getNormal() { throw new AssertionError(); }
    public enum Plane implements java.lang.Iterable<net.minecraft.core.Direction>, java.util.function.Predicate<net.minecraft.core.Direction> {
        HORIZONTAL;
        public boolean test(net.minecraft.core.Direction a0) { throw new AssertionError(); }
        public java.util.Iterator<net.minecraft.core.Direction> iterator() { throw new AssertionError(); }
    }
}
