package net.minecraft.client.resources.sounds;

public abstract class AbstractTickableSoundInstance extends net.minecraft.client.resources.sounds.AbstractSoundInstance implements net.minecraft.client.resources.sounds.TickableSoundInstance {
    protected AbstractTickableSoundInstance(net.minecraft.sounds.SoundEvent a0, net.minecraft.sounds.SoundSource a1, net.minecraft.util.RandomSource a2) { }
    protected final void stop() { throw new AssertionError(); }
    public boolean isStopped() { throw new AssertionError(); }
}
