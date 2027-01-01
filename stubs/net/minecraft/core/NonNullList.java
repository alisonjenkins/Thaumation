package net.minecraft.core;

public class NonNullList<E> extends java.util.AbstractList<E> {
    public E get(int a0) { throw new AssertionError(); }
    public E remove(int a0) { throw new AssertionError(); }
    public E set(int a0, E a1) { throw new AssertionError(); }
    public int size() { throw new AssertionError(); }
    public static <E> net.minecraft.core.NonNullList<E> withSize(int a0, E a1) { throw new AssertionError(); }
    public void add(int a0, E a1) { throw new AssertionError(); }
    public void clear() { throw new AssertionError(); }
}
