package net.minecraft.world.entity.vehicle;

public class Boat extends net.minecraft.world.entity.vehicle.VehicleEntity implements net.minecraft.world.entity.Leashable, net.minecraft.world.entity.VariantHolder<net.minecraft.world.entity.vehicle.Boat.Type>, net.neoforged.neoforge.common.extensions.IBoatExtension {
    public enum Type implements net.minecraft.util.StringRepresentable, net.neoforged.fml.common.asm.enumextension.IExtensibleEnum {
        ;
        public java.lang.String getSerializedName() { throw new AssertionError(); }
    }
}
