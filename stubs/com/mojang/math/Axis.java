package com.mojang.math;

public interface Axis {
    default public org.joml.Quaternionf rotationDegrees(float a0) { throw new AssertionError(); }
    public abstract org.joml.Quaternionf rotation(float a0);
    public static com.mojang.math.Axis YP = null;
}
