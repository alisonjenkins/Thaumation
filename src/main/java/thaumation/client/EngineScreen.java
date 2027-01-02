package thaumation.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.neoforged.neoforge.network.PacketDistributor;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.engine.CutPayload;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineState;
import thaumation.engine.EngineWork;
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
    private static final int ROUSE_WIDTH = 50;
    private static final int ROUSE_HEIGHT = 13;
    /** The first row of shapes in sight. */
    private int firstRow;
    private Button rouse;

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
        rouse = addRenderableWidget(Button.builder(Component.translatable("screen.thaumation.engine.rouse"), pressed -> press(EngineMenu.ROUSE))
                .bounds(leftPos + imageWidth - 8 - ROUSE_WIDTH, topPos + 4, ROUSE_WIDTH, ROUSE_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("screen.thaumation.engine.rouse.hint"))).build());
        rouse.visible = stilled();
    }

    private boolean stilled() {
        return menu.engine() != null && menu.engine().stilled();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        rouse.visible = stilled();
    }

    private EngineWork work() {
        return menu.engine() == null ? EngineWork.FABRICO : menu.engine().engineWork();
    }

    private List<RecipeHolder<StonecutterRecipe>> shapes() {
        ItemStack stone = menu.uncut();
        return work() != EngineWork.INSTRUMENTUM || stone.isEmpty() ? List.of()
                : minecraft.level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, new SingleRecipeInput(stone), minecraft.level);
    }

    /** The place in the whole list of the shape that the grid shows in this cell, or one past its end. */
    private int shape(int cell, int all) {
        firstRow = Math.clamp(firstRow, 0, Math.max(0, Math.ceilDiv(all, 3) - 3));
        return firstRow * 3 + cell;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        if (work() == EngineWork.INSTRUMENTUM && patternCell(x, y) >= 0) {
            firstRow -= (int) Math.signum(up);
            return true;
        }
        return super.mouseScrolled(x, y, across, up);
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
            if (work() == EngineWork.FABRICO) {
                press(cell);
                return true;
            }
            List<RecipeHolder<StonecutterRecipe>> shapes = shapes();
            int shape = shape(cell, shapes.size());
            if (shape < shapes.size()) {
                PacketDistributor.sendToServer(new CutPayload(menu.containerId, shapes.get(shape).id()));
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1));
            }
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
            EngineWork work = work();
            List<RecipeHolder<StonecutterRecipe>> shapes = shapes();
            int shape = shape(cell, shapes.size());
            ItemStack shown = work == EngineWork.FABRICO ? engine.shownItems().get(cell)
                    : shape < shapes.size() ? shapes.get(shape).value().getResultItem(minecraft.level.registryAccess()) : ItemStack.EMPTY;
            if (shown.isEmpty()) {
                String hint = work == EngineWork.FABRICO ? "show" : work == EngineWork.INSTRUMENTUM ? "shape" : "nothing";
                graphics.renderTooltip(font, font.split(Component.translatable("screen.thaumation.engine." + hint + ".hint"), 160), mouseX, mouseY);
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
        EngineWork work = work();
        if (work == EngineWork.FABRICO) {
            drawPattern(graphics, engine, hovered);
        } else {
            drawShapes(graphics, engine, hovered);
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

    private void drawPattern(GuiGraphics graphics, EssentiaEngineBlockEntity engine, int hovered) {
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
    }

    /** What the stone can be cut into, with the chosen shape ringed. Other work needs no choice, so its cells are dimmed. */
    private void drawShapes(GuiGraphics graphics, EssentiaEngineBlockEntity engine, int hovered) {
        List<RecipeHolder<StonecutterRecipe>> shapes = shapes();
        for (int i = 0; i < 9; i++) {
            int y = topPos + EngineMenu.GRID_Y + i / 3 * EngineMenu.CELL;
            int x = leftPos + EngineMenu.PATTERN_X + i % 3 * EngineMenu.CELL;
            int shape = shape(i, shapes.size());
            if (shape >= shapes.size()) {
                graphics.fill(x, y, x + 16, y + 16, ABOVE_ITEMS, FADE);
                continue;
            }
            graphics.renderFakeItem(shapes.get(shape).value().getResultItem(minecraft.level.registryAccess()), x, y);
            if (shapes.get(shape).id().equals(engine.cut())) {
                graphics.renderOutline(x - 1, y - 1, 18, 18, GLOW);
            }
            if (i == hovered) {
                graphics.fill(x, y, x + 16, y + 16, ABOVE_ITEMS, HOVER);
            }
        }
        if (shapes.size() > 9) {
            int rows = Math.ceilDiv(shapes.size(), 3);
            int x = leftPos + EngineMenu.PATTERN_X + GRID;
            int top = topPos + EngineMenu.GRID_Y;
            graphics.fill(x, top + GRID * firstRow / rows, x + 2, top + GRID * (firstRow + 3) / rows, GLOW);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(title, imageWidth - 16 - (rouse.visible ? ROUSE_WIDTH + 4 : 0))), 8, 7, TEXT, false);
        EngineWork work = work();
        String choose = work == EngineWork.FABRICO ? "show" : work == EngineWork.INSTRUMENTUM ? "shape" : "nothing";
        graphics.drawString(font, Component.translatable("screen.thaumation.engine." + choose), EngineMenu.PATTERN_X, 18, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.feed"), EngineMenu.CELLS_X, 18, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.take"), EngineMenu.RESULTS_X, 18, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.engine.keep"), 8, KEEP_Y + 4, TEXT, false);
        String kept = menu.kept() == 0 ? Component.translatable("screen.thaumation.engine.keep.all").getString() : Integer.toString(menu.kept());
        graphics.drawString(font, kept, COUNT_X - font.width(kept) / 2, KEEP_Y + 4, TEXT, false);
        EssentiaEngineBlockEntity engine = menu.engine();
        if (engine != null) {
            boolean well = engine.shownState() == EngineState.WORKING || engine.shownState() == EngineState.ENOUGH
                    || engine.shownState() == EngineState.STILLED;
            graphics.drawWordWrap(font, engine.shownState().message(), 8, STATE_Y, 179, well ? TEXT : TEXT_TROUBLE);
        }
    }
}
