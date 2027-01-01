package net.minecraft.core;

public enum Direction implements net.minecraft.util.StringRepresentable {
    DOWN, UP, NORTH, WEST, EAST;
    public java.lang.String getSerializedName() { throw new AssertionError(); }
    public net.minecraft.core.Direction getClockWise() { throw new AssertionError(); }
    public net.minecraft.core.Direction getCounterClockWise() { throw new AssertionError(); }
    public net.minecraft.core.Direction getOpposite() { throw new AssertionError(); }
}
