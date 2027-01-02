package net.minecraft.client.gui.components;

public abstract class AbstractWidget implements net.minecraft.client.gui.components.Renderable, net.minecraft.client.gui.components.events.GuiEventListener, net.minecraft.client.gui.layouts.LayoutElement, net.minecraft.client.gui.narration.NarratableEntry, net.neoforged.neoforge.client.extensions.IAbstractWidgetExtension {
    protected abstract void renderWidget(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, float a3);
    protected abstract void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput a0);
    protected int height;
    protected int width;
    protected void defaultButtonNarrationText(net.minecraft.client.gui.narration.NarrationElementOutput a0) { throw new AssertionError(); }
    public boolean active;
    public boolean isFocused() { throw new AssertionError(); }
    public boolean isMouseOver(double a0, double a1) { throw new AssertionError(); }
    public boolean visible;
    public final void render(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, float a3) { throw new AssertionError(); }
    public int getX() { throw new AssertionError(); }
    public int getY() { throw new AssertionError(); }
    public void setTooltip(net.minecraft.client.gui.components.Tooltip a0) { throw new AssertionError(); }
    public void setY(int a0) { throw new AssertionError(); }
}
