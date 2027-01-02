package net.minecraft.client;

public class Minecraft extends net.minecraft.util.thread.ReentrantBlockableEventLoop<java.lang.Runnable> implements com.mojang.blaze3d.platform.WindowEventHandler, net.neoforged.neoforge.client.extensions.IMinecraftExtension {
    public boolean isPaused() { throw new AssertionError(); }
    public com.mojang.blaze3d.platform.Window getWindow() { throw new AssertionError(); }
    public java.util.function.Function<net.minecraft.resources.ResourceLocation, net.minecraft.client.renderer.texture.TextureAtlasSprite> getTextureAtlas(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public net.minecraft.client.DeltaTracker getTimer() { throw new AssertionError(); }
    public net.minecraft.client.gui.Font font;
    public net.minecraft.client.multiplayer.ClientLevel level;
    public net.minecraft.client.multiplayer.MultiPlayerGameMode gameMode;
    public net.minecraft.client.player.LocalPlayer player;
    public net.minecraft.client.renderer.GameRenderer gameRenderer;
    public net.minecraft.client.renderer.RenderBuffers renderBuffers() { throw new AssertionError(); }
    public net.minecraft.client.renderer.entity.ItemRenderer getItemRenderer() { throw new AssertionError(); }
    public net.minecraft.client.sounds.SoundManager getSoundManager() { throw new AssertionError(); }
    public net.minecraft.world.phys.HitResult hitResult;
    public static net.minecraft.client.Minecraft getInstance() { throw new AssertionError(); }
    public void close() { throw new AssertionError(); }
    public void setScreen(net.minecraft.client.gui.screens.Screen a0) { throw new AssertionError(); }
}
