package thaumation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;

@IPNPlayerSideOnly
public final class EddyScreen extends SearchScreen<EddyMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/eddy_heart.png");
    private static final int TEXT_FULL = 0x9C2A1E;

    public EddyScreen(EddyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TEXTURE, "screen.thaumation.held", 5, 220);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        drawLimit(graphics, "screen.thaumation.kinds", menu.amounts().size(), menu.limits().kinds(), 113);
        drawLimit(graphics, "screen.thaumation.amount", menu.total(), menu.limits().items(), 124);
    }

    private void drawLimit(GuiGraphics graphics, String key, long held, long limit, int y) {
        if (limit > 0) {
            graphics.drawString(font, Component.translatable(key, whole(held), whole(limit)), GRID_X, y, held < limit ? TEXT : TEXT_FULL, false);
        }
    }
}
