package net.minecraft.world.level.material;

public abstract class Fluid implements net.neoforged.neoforge.common.extensions.IFluidExtension {
    public net.neoforged.neoforge.fluids.FluidType getFluidType() { throw new AssertionError(); }
}
