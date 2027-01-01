package thaumation.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;

@IPNPlayerSideOnly
public final class EngineScreen extends AbstractContainerScreen<EngineMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/essentia_engine.png");
    private static final int TEXT = 0x4A3424;
    private static final int TEXT_TROUBLE = 0x9C2A1E;
    private static final int FADE = 0xA04A5C68;
    private static final int OPAQUE = 0xFF000000;
    private static final int GLOW = 0xFFF0BD55;
    private static final int HOVER = 0x80FFFFFF;
    private static final int ABOVE_ITEMS = 200;
    private static final int GRID = 3 * EngineMenu.CELL - 2;
    private static final int PROGRESS_Y = 83;
    private static final int TANK_X = 123;
    private static final int TANK_Y = 91;
    private static final int TANK_WIDTH = 63;
    private static final int TANK_HEIGHT = 8;
    private static final int KEEP_Y = 106;
    private static final int STEP_WIDTH = 24;
    private static final int STEP_HEIGHT = 15;
    private static final int[] STEP_X = {54, 79, 138, 163};
    private static final int RESULT_X = 34;
    private static final int COUNT_X = 120;
    private static final int STATE_Y = 125;

    public EngineScreen(EngineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 195;
        imageHeight = 228;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < EngineMenu.STEPS.length; i++) {
            int step = EngineMenu.STEPS[i];
            int button = EngineMenu.FIRST_STEP + i;
            addRenderableWidget(Button.builder(Component.literal(step > 0 ? "+" + step : "\u2212" + -step), pressed -> press(button))
                    .bounds(leftPos + STEP_X[i], topPos + KEEP_Y, STEP_WIDTH, STEP_HEIGHT).build());
        }
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private int patternCell(double x, double y) {
        if (!isHovering(EngineMenu.PATTERN_X, EngineMenu.GRID_Y, GRID, GRID, x, y)) {
            return -1;
        }
        int column = (int) (x - leftPos - EngineMenu.PATTERN_X) / EngineMenu.CELL;
        int row = (int) (y - topPos - EngineMenu.GRID_Y) / EngineMenu.CELL;
        return Math.clamp(column, 0, 2) + 3 * Math.clamp(row, 0, 2);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int cell = patternCell(x, y);
        if (cell >= 0) {
            press(cell);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        EssentiaEngineBlockEntity engine = menu.engine();
        if (engine == null || !menu.getCarried().isEmpty()) {
            return;
        }
        int cell = patternCell(mouseX, mouseY);
        if (cell >= 0) {
            ItemStack shown = engine.shownItems().get(cell);
            if (shown.isEmpty()) {
                graphics.renderTooltip(font, font.split(Component.translatable("screen.thaumation.engine.show.hint"), 160), mouseX, mouseY);
            } else {
                graphics.renderTooltip(font, shown, mouseX, mouseY);
            }
        } else if (isHovering(TANK_X, TANK_Y, TANK_WIDTH, TANK_HEIGHT, mouseX, mouseY)) {
            Component holds = Component.translatable("message.thaumation.engine.holds", engine.amount(), Config.ENGINE_ESSENTIA.get());
            graphics.renderComponentTooltip(font, engine.aspect() == null ? List.of(holds) : List.of(AspectComponents.name(engine.aspect()), holds), mouseX, mouseY);
        } else if (isHovering(RESULT_X, KEEP_Y, 16, 16, mouseX, mouseY) && !engine.result().isEmpty()) {
            graphics.renderTooltip(font, engine.result(), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        EssentiaEngineBlockEntity engine = menu.engine();
        if (engine == null) {
            return;
        }
        int hovered = patternCell(mouseX, mouseY);
        for (int i = 0; i < engine.shownItems().size(); i++) {
            int y = topPos + EngineMenu.GRID_Y + i / 3 * EngineMenu.CELL;
            int x = leftPos + EngineMenu.PATTERN_X + i % 3 * EngineMenu.CELL;
            ItemStack shown = engine.shownItems().get(i);
            graphics.renderFakeItem(shown, x, y);
            if (i == hovered) {
                graphics.fill(x, y, x + 16, y + 16, ABOVE_ITEMS, HOVER);
            }
            if (!shown.isEmpty() && !menu.getSlot(i).hasItem()) {
                int cellX = leftPos + EngineMenu.CELLS_X + i % 3 * EngineMenu.CELL;
                graphics.renderFakeItem(shown, cellX, y);
                graphics.fill(cellX, y, cellX + 16, y + 16, ABOVE_ITEMS, FADE);
            }
        }
        graphics.renderFakeItem(engine.result(), leftPos + RESULT_X, topPos + KEEP_Y);
        int worked = Math.round(GRID * menu.progress());
        graphics.fill(leftPos + EngineMenu.RESULTS_X, topPos + PROGRESS_Y, leftPos + EngineMenu.RESULTS_X + worked, topPos + PROGRESS_Y + 2, GLOW);
        if (engine.aspect() != null) {
            int filled = Math.min(TANK_WIDTH, Math.ceilDiv(TANK_WIDTH * engine.amount(), Config.ENGINE_ESSENTIA.get()));
            graphics.fill(leftPos + TANK_X, topPos + TANK_Y, leftPos + TANK_X + filled, topPos + TANK_Y + TANK_HEIGHT,
                    OPAQUE | engine.aspect().value().color());
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 7, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.show"), EngineMenu.PATTERN_X, 18, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.feed"), EngineMenu.CELLS_X, 18, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.take"), EngineMenu.RESULTS_X, 18, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.keep"), 8, KEEP_Y + 4, TEXT, false);
        String kept = Integer.toString(menu.kept());
        graphics.drawString(font, kept, COUNT_X - font.width(kept) / 2, KEEP_Y + 4, TEXT, false);
        EssentiaEngineBlockEntity engine = menu.engine();
        if (engine != null) {
            boolean well = engine.state() == EngineState.WORKING || engine.state() == EngineState.ENOUGH;
            graphics.drawWordWrap(font, engine.state().message(), 8, STATE_Y, 179, well ? TEXT : TEXT_TROUBLE);
        }
    }
}
