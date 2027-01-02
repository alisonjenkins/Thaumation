package net.minecraft.world.level;

public interface EntityGetter {
    default public <T extends net.minecraft.world.entity.Entity> java.util.List<T> getEntitiesOfClass(java.lang.Class<T> a0, net.minecraft.world.phys.AABB a1, java.util.function.Predicate<? super T> a2) { throw new AssertionError(); }
}
