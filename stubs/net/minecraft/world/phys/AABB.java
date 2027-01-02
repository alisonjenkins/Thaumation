package net.minecraft.world.phys;

public class AABB {
    public AABB(double a0, double a1, double a2, double a3, double a4, double a5) { }
    public AABB(net.minecraft.core.BlockPos a0) { }
    public AABB(net.minecraft.world.phys.Vec3 a0, net.minecraft.world.phys.Vec3 a1) { }
    public double maxX;
    public double maxZ;
    public double minX;
    public double minZ;
    public net.minecraft.world.phys.AABB deflate(double a0) { throw new AssertionError(); }
    public net.minecraft.world.phys.AABB expandTowards(double a0, double a1, double a2) { throw new AssertionError(); }
    public net.minecraft.world.phys.AABB inflate(double a0) { throw new AssertionError(); }
    public net.minecraft.world.phys.AABB inflate(double a0, double a1, double a2) { throw new AssertionError(); }
    public net.minecraft.world.phys.AABB minmax(net.minecraft.world.phys.AABB a0) { throw new AssertionError(); }
    public static net.minecraft.world.phys.AABB ofSize(net.minecraft.world.phys.Vec3 a0, double a1, double a2, double a3) { throw new AssertionError(); }
}
