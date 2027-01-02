package net.minecraft.world.entity;

public class EntityType<T extends net.minecraft.world.entity.Entity> implements net.minecraft.world.flag.FeatureElement, net.minecraft.world.level.entity.EntityTypeTest<net.minecraft.world.entity.Entity, T> {
    public T create(net.minecraft.world.level.Level a0) { throw new AssertionError(); }
}
