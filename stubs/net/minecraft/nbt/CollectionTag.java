package net.minecraft.nbt;

public abstract class CollectionTag<T extends net.minecraft.nbt.Tag> extends java.util.AbstractList<T> implements net.minecraft.nbt.Tag {
    public abstract T remove(int a0);
    public abstract T set(int a0, T a1);
    public abstract void add(int a0, T a1);
}
