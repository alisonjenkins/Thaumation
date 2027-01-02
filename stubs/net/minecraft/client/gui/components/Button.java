package net.minecraft.client.gui.components;

public class Button extends net.minecraft.client.gui.components.AbstractButton {
    protected Button(int a0, int a1, int a2, int a3, net.minecraft.network.chat.Component a4, net.minecraft.client.gui.components.Button.OnPress a5, net.minecraft.client.gui.components.Button.CreateNarration a6) { super((int) 0, (int) 0, (int) 0, (int) 0, (net.minecraft.network.chat.Component) null); }
    public static net.minecraft.client.gui.components.Button.Builder builder(net.minecraft.network.chat.Component a0, net.minecraft.client.gui.components.Button.OnPress a1) { throw new AssertionError(); }
    public void onPress() { throw new AssertionError(); }
    public void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput a0) { throw new AssertionError(); }
    public static class Builder {
        public net.minecraft.client.gui.components.Button build() { throw new AssertionError(); }
        public net.minecraft.client.gui.components.Button.Builder bounds(int a0, int a1, int a2, int a3) { throw new AssertionError(); }
        public net.minecraft.client.gui.components.Button.Builder tooltip(net.minecraft.client.gui.components.Tooltip a0) { throw new AssertionError(); }
    }
    public interface CreateNarration {
    }
    public interface OnPress {
        public abstract void onPress(net.minecraft.client.gui.components.Button a0);
    }
}
