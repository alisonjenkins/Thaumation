package net.minecraft.client.gui.components;

public abstract class AbstractButton extends net.minecraft.client.gui.components.AbstractWidget {
    protected void renderWidget(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, float a3) { throw new AssertionError(); }
    public AbstractButton(int a0, int a1, int a2, int a3, net.minecraft.network.chat.Component a4) { }
    public abstract void onPress();
    public void renderString(net.minecraft.client.gui.GuiGraphics a0, net.minecraft.client.gui.Font a1, int a2) { throw new AssertionError(); }
}
