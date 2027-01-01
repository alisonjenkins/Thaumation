package net.minecraft.nbt;

public interface Tag {
    public abstract net.minecraft.nbt.Tag copy();
    public static final byte TAG_COMPOUND = (byte) 10;
}
