package net.minecraft.client.gui.screens.inventory;

public abstract class AbstractContainerScreen<T extends net.minecraft.world.inventory.AbstractContainerMenu> extends net.minecraft.client.gui.screens.Screen implements net.minecraft.client.gui.screens.inventory.MenuAccess<T> {
    protected T menu;
    protected abstract void renderBg(net.minecraft.client.gui.GuiGraphics a0, float a1, int a2, int a3);
    protected boolean isHovering(int a0, int a1, int a2, int a3, double a4, double a5) { throw new AssertionError(); }
    protected int imageHeight;
    protected int imageWidth;
    protected int leftPos;
    protected int topPos;
    protected java.util.List<net.minecraft.network.chat.Component> getTooltipFromContainerItem(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    protected void containerTick() { throw new AssertionError(); }
    protected void init() { throw new AssertionError(); }
    protected void renderLabels(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2) { throw new AssertionError(); }
    protected void renderTooltip(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2) { throw new AssertionError(); }
    public AbstractContainerScreen(T a0, net.minecraft.world.entity.player.Inventory a1, net.minecraft.network.chat.Component a2) { super((net.minecraft.network.chat.Component) null); }
    public boolean keyPressed(int a0, int a1, int a2) { throw new AssertionError(); }
    public boolean mouseClicked(double a0, double a1, int a2) { throw new AssertionError(); }
    public boolean mouseDragged(double a0, double a1, int a2, double a3, double a4) { throw new AssertionError(); }
    public boolean mouseReleased(double a0, double a1, int a2) { throw new AssertionError(); }
    public static void renderSlotHighlight(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, int a3) { throw new AssertionError(); }
    public void render(net.minecraft.client.gui.GuiGraphics a0, int a1, int a2, float a3) { throw new AssertionError(); }
}
