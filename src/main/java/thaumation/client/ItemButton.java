package thaumation.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A large square button that shows an item, and perhaps a number. */
final class ItemButton extends AbstractButton {
    private static final int LIT = 0xFF70C4CC;

    private final ItemStack icon;
    private final Runnable pressed;
    private boolean chosen;
    private int count;

    ItemButton(int x, int y, int side, ItemStack icon, Component name, Runnable pressed) {
        super(x, y, side, side, name);
        this.icon = icon;
        this.pressed = pressed;
        setTooltip(Tooltip.create(name));
    }

    void chosen(boolean chosen) {
        this.chosen = chosen;
    }

    void count(int count) {
        this.count = count;
    }

    @Override
    public void onPress() {
        pressed.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        int x = getX() + (width - 16) / 2;
        int y = getY() + (height - 16) / 2;
        graphics.renderFakeItem(icon, x, y);
        if (count > 0) {
            graphics.renderItemDecorations(Minecraft.getInstance().font, icon, x, y, Integer.toString(count));
        }
        if (chosen) {
            graphics.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, LIT);
        }
    }

    /** The icon says it. */
    @Override
    public void renderString(GuiGraphics graphics, Font font, int colour) {
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
