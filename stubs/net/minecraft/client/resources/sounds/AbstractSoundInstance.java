package net.minecraft.client.resources.sounds;

public abstract class AbstractSoundInstance implements net.minecraft.client.resources.sounds.SoundInstance {
    protected boolean looping;
    protected double x;
    protected double y;
    protected double z;
    protected float pitch;
    protected float volume;
    protected int delay;
    protected net.minecraft.client.resources.sounds.SoundInstance.Attenuation attenuation;
}
