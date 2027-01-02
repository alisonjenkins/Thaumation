package net.minecraft.server.level;

public class ServerPlayer extends net.minecraft.world.entity.player.Player {
    public boolean isSpectator() { throw new AssertionError(); }
    public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider a0, java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> a1) { throw new AssertionError(); }
    public net.minecraft.server.MinecraftServer server;
    public net.minecraft.server.level.ServerLevel serverLevel() { throw new AssertionError(); }
    public net.minecraft.server.level.ServerPlayerGameMode gameMode;
    public void displayClientMessage(net.minecraft.network.chat.Component a0, boolean a1) { throw new AssertionError(); }
    public static final class RespawnPosAngle {
        public final boolean equals(java.lang.Object a0) { throw new AssertionError(); }
        public final int hashCode() { throw new AssertionError(); }
        public final java.lang.String toString() { throw new AssertionError(); }
    }
}
