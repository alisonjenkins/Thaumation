package net.minecraft.util;

public interface RandomSource {
    public abstract double nextDouble();
    public abstract float nextFloat();
    public abstract int nextInt(int a0);
    public abstract long nextLong();
    public static net.minecraft.util.RandomSource create() { throw new AssertionError(); }
    public static net.minecraft.util.RandomSource create(long a0) { throw new AssertionError(); }
}
