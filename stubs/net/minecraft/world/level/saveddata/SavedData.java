package net.minecraft.world.level.saveddata;

public abstract class SavedData {
    public SavedData() { }
    public abstract net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag a0, net.minecraft.core.HolderLookup.Provider a1);
    public void save(java.io.File a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    public void setDirty() { throw new AssertionError(); }
    public static final class Factory<T extends net.minecraft.world.level.saveddata.SavedData> {
        public Factory(java.util.function.Supplier<T> a0, java.util.function.BiFunction<net.minecraft.nbt.CompoundTag, net.minecraft.core.HolderLookup.Provider, T> a1) { }
        public Factory(java.util.function.Supplier<T> a0, java.util.function.BiFunction<net.minecraft.nbt.CompoundTag, net.minecraft.core.HolderLookup.Provider, T> a1, net.minecraft.util.datafix.DataFixTypes a2) { }
        public final boolean equals(java.lang.Object a0) { throw new AssertionError(); }
        public final int hashCode() { throw new AssertionError(); }
        public final java.lang.String toString() { throw new AssertionError(); }
    }
}
