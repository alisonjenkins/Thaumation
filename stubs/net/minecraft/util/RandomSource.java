package net.minecraft.util;

public interface RandomSource {
    public abstract double nextDouble();
    public static net.minecraft.util.RandomSource create(long a0) { throw new AssertionError(); }
}
