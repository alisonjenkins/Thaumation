package net.minecraft.world.level;

public interface LevelWriter {
    default public boolean addFreshEntity(net.minecraft.world.entity.Entity a0) { throw new AssertionError(); }
}
