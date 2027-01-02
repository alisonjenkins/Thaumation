package net.minecraft.client.player;

public abstract class AbstractClientPlayer extends net.minecraft.world.entity.player.Player {
    public boolean isSpectator() { throw new AssertionError(); }
}
