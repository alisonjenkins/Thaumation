package net.minecraft.network.codec;

public interface StreamDecoder<I, T> {
    public abstract T decode(I a0);
}
