package net.minecraft.core;

public enum Direction implements net.minecraft.util.StringRepresentable {
    DOWN, UP, NORTH, WEST, EAST;
    public float toYRot() { throw new AssertionError(); }
    public int getStepX() { throw new AssertionError(); }
    public int getStepZ() { throw new AssertionError(); }
    public java.lang.String getSerializedName() { throw new AssertionError(); }
    public net.minecraft.core.Direction getClockWise() { throw new AssertionError(); }
    public net.minecraft.core.Direction getCounterClockWise() { throw new AssertionError(); }
    public net.minecraft.core.Direction getOpposite() { throw new AssertionError(); }
    public net.minecraft.core.Direction.Axis getAxis() { throw new AssertionError(); }
    public net.minecraft.core.Vec3i getNormal() { throw new AssertionError(); }
    public static net.minecraft.core.Direction fromYRot(double a0) { throw new AssertionError(); }
    public enum Axis implements net.minecraft.util.StringRepresentable, java.util.function.Predicate<net.minecraft.core.Direction> {
        Y;
        public boolean isVertical() { throw new AssertionError(); }
        public boolean test(net.minecraft.core.Direction a0) { throw new AssertionError(); }
        public java.lang.String getSerializedName() { throw new AssertionError(); }
    }
    public enum Plane implements java.lang.Iterable<net.minecraft.core.Direction>, java.util.function.Predicate<net.minecraft.core.Direction> {
        HORIZONTAL;
        public boolean test(net.minecraft.core.Direction a0) { throw new AssertionError(); }
        public java.util.Iterator<net.minecraft.core.Direction> iterator() { throw new AssertionError(); }
    }
}
