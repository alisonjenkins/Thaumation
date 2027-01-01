package net.minecraft.network.codec;

public interface StreamEncoder<O, T> {
    public abstract void encode(O a0, T a1);
}
