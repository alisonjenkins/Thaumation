package net.minecraft.world.inventory;

public abstract class DataSlot {
    public abstract int get();
    public abstract void set(int a0);
    public static net.minecraft.world.inventory.DataSlot standalone() { throw new AssertionError(); }
}
