package net.minecraft.world.level;

public interface LevelTimeAccess extends net.minecraft.world.level.LevelReader {
    default public int getMoonPhase() { throw new AssertionError(); }
}
