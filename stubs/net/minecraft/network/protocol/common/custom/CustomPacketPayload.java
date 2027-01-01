package net.minecraft.network.protocol.common.custom;

public interface CustomPacketPayload {
    public abstract net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<? extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> type();
    public static final class Type<T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> {
        public Type(net.minecraft.resources.ResourceLocation a0) { }
        public final boolean equals(java.lang.Object a0) { throw new AssertionError(); }
        public final int hashCode() { throw new AssertionError(); }
        public final java.lang.String toString() { throw new AssertionError(); }
    }
}
