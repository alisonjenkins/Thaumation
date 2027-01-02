package net.minecraft.client.gui.screens;

public abstract class Screen extends net.minecraft.client.gui.components.events.AbstractContainerEventHandler implements net.minecraft.client.gui.components.Renderable {
    protected <T extends net.minecraft.client.gui.components.events.GuiEventListener & net.minecraft.client.gui.components.Renderable & net.minecraft.client.gui.narration.NarratableEntry> T addRenderableWidget(T a0) { throw new AssertionError(); }
    protected Screen(net.minecraft.network.chat.Component a0) { }
    protected net.minecraft.client.Minecraft minecraft;
    protected net.minecraft.client.gui.Font font;
    protected net.minecraft.network.chat.Component title;
    protected void init() { throw new AssertionError(); }
    public boolean isPauseScreen() { throw new AssertionError(); }
    public boolean keyPressed(int a0, int a1, int a2) { throw new AssertionError(); }
    public int height;
    public int width;
    public static boolean hasShiftDown() { throw new AssertionError(); }
    public void onClose() { throw new AssertionError(); }
    public void render(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, float a3) { throw new AssertionError(); }
    public void renderBackground(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, float a3) { throw new AssertionError(); }
    public void renderTransparentBackground(net.minecraft.client.gui.GuiGraphics a0) { throw new AssertionError(); }
    public void tick() { throw new AssertionError(); }
}
