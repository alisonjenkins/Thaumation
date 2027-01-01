package net.minecraft.client.gui.components.events;

public interface ContainerEventHandler extends net.minecraft.client.gui.components.events.GuiEventListener {
    default public boolean keyPressed(int a0, int a1, int a2) { throw new AssertionError(); }
    default public boolean mouseClicked(double a0, double a1, int a2) { throw new AssertionError(); }
    default public boolean mouseDragged(double a0, double a1, int a2, double a3, double a4) { throw new AssertionError(); }
    default public boolean mouseReleased(double a0, double a1, int a2) { throw new AssertionError(); }
    default public boolean mouseScrolled(double a0, double a1, double a2, double a3) { throw new AssertionError(); }
}
