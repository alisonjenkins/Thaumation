package net.minecraft.client.gui.components;

public class Button extends net.minecraft.client.gui.components.AbstractButton {
    public static net.minecraft.client.gui.components.Button.Builder builder(net.minecraft.network.chat.Component a0, net.minecraft.client.gui.components.Button.OnPress a1) { throw new AssertionError(); }
    public static class Builder {
        public net.minecraft.client.gui.components.Button build() { throw new AssertionError(); }
        public net.minecraft.client.gui.components.Button.Builder bounds(int a0, int a1, int a2, int a3) { throw new AssertionError(); }
    }
    public interface OnPress {
        public abstract void onPress(net.minecraft.client.gui.components.Button a0);
    }
}
