package thaumation.client;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;

@IPNPlayerSideOnly
public final class EddyScreen extends SearchScreen<EddyMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/eddy_heart.png");
    private static final int TEXT_FULL = 0x9C2A1E;
    private static final int SIDE = 24;

    @Nullable
    private ItemButton wishes;
    @Nullable
    private ItemButton work;

    public EddyScreen(EddyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TEXTURE, "screen.thaumation.held", 5, 220);
    }

    /** They stand beside the screen, and only for a storm that can have things made. */
    @Override
    protected void init() {
        super.init();
        wishes = addRenderableWidget(new ItemButton(leftPos + imageWidth + 2, topPos + 20, SIDE, new ItemStack(Thaumation.SIGIL_MAKE.get()),
                Component.translatable("screen.thaumation.making.choose"), () -> onlyMakeable(!onlyMakeable())));
        work = addRenderableWidget(new ItemButton(leftPos + imageWidth + 2, topPos + 20 + SIDE + 4, SIDE, new ItemStack(Items.CLOCK),
                Component.translatable("screen.thaumation.making.jobs"), () -> minecraft.setScreen(new JobsScreen(this, menu))));
        showButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        showButtons();
    }

    private void showButtons() {
        wishes.visible = !menu.makeable().isEmpty();
        if (!wishes.visible && onlyMakeable()) {
            onlyMakeable(false);
        }
        wishes.chosen(onlyMakeable());
        work.visible = wishes.visible || !menu.making().jobs().isEmpty();
        work.count(menu.making().jobs().size());
    }

    /** Where the buttons beside the screen lie, for mods that draw there too. */
    public List<Rect2i> beside() {
        return wishes != null && (wishes.visible || work.visible) ? List.of(new Rect2i(wishes.getX(), wishes.getY(), SIDE, 2 * SIDE + 4)) : List.of();
    }

    @Override
    protected void askFor(int id, ItemStack stack) {
        minecraft.setScreen(new AskScreen(this, menu, id, stack));
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        drawLimit(graphics, "screen.thaumation.kinds", menu.kinds(), menu.limits().kinds(), 113);
        drawLimit(graphics, "screen.thaumation.amount", menu.total(), menu.limits().items(), 124);
    }

    private void drawLimit(GuiGraphics graphics, String key, long held, long limit, int y) {
        if (limit > 0) {
            graphics.drawString(font, Component.translatable(key, whole(held), whole(limit)), GRID_X, y, held < limit ? TEXT : TEXT_FULL, false);
        }
    }
}
