package thaumation.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Thaumation;
import thaumation.stream.Choice;
import thaumation.stream.Portion;
import thaumation.stream.Sigil;
import thaumation.stream.SigilItem;
import thaumation.stream.SpoutBlockEntity;
import thaumation.stream.SpoutMenu;
import thaumation.stream.Wait;

@IPNPlayerSideOnly
public final class SpoutScreen extends AbstractContainerScreen<SpoutMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/spout.png");
    private static final int TEXT = 0x4A3424;
    private static final int TEXT_TROUBLE = 0x9C2A1E;
    private static final int HOVER = 0x80FFFFFF;
    private static final int ABOVE_ITEMS = 200;
    private static final int SIGIL_Y = 20;
    private static final int SIGIL_TEXT_X = 30;
    private static final int NAMED_TEXT_Y = 42;
    private static final int NAMED_Y = 53;
    private static final int LOWER_TEXT_Y = 76;
    private static final int LOWER_Y = 87;
    private static final int STATE_Y = 109;
    private static final int TEXT_WIDTH = 179;
    private static final int ROW = SpoutMenu.ASPECTS * SpoutMenu.CELL;
    private static final int STEP_WIDTH = 24;
    private static final int STEP_HEIGHT = 15;
    private static final int[] STEP_X = {8, 33, 58, 113, 138, 163};
    private static final int COUNT_X = 97;
    /** The wells for aspects lie beside the screen in the texture, as a Spout that keeps has none. */
    private static final int WELLS_U = 0;
    private static final int WELLS_V = 220;

    /** For the Sigil of Making, which needs a row of its own for the buttons. */
    private static final int MAKE_STEP_Y = 108;
    private static final int STOCK_X = 76;
    private static final int STOCK_WIDTH = 46;
    private static final int SELECTED = 0xFF2A9AA4;

    private final List<Button> steps = new ArrayList<>();
    /** The number that the buttons change, by its place among {@link SpoutMenu#NUMBERS}. */
    private int selected = SpoutMenu.STOCK;

    public SpoutScreen(SpoutMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 195;
        imageHeight = 214;
    }

    @Override
    protected void init() {
        super.init();
        steps.clear();
        for (int i = 0; i < SpoutMenu.STEPS.length; i++) {
            int step = SpoutMenu.STEPS[i];
            int place = i;
            steps.add(addRenderableWidget(Button.builder(Component.literal(step > 0 ? "+" + step : "\u2212" + -step), pressed -> press(makes()
                            ? SpoutMenu.FIRST_NUMBER + selected * SpoutMenu.STEPS.length + place : SpoutMenu.FIRST_STEP + place))
                    .bounds(leftPos + STEP_X[i], topPos + LOWER_Y, STEP_WIDTH, STEP_HEIGHT).build()));
        }
        showSteps();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        showSteps();
    }

    private void showSteps() {
        if (selected != SpoutMenu.STOCK && portion(selected) == null) {
            selected = SpoutMenu.STOCK;
        }
        steps.forEach(step -> {
            step.visible = keeps() || makes();
            step.setY(topPos + (makes() ? MAKE_STEP_Y : LOWER_Y));
        });
    }

    private boolean keeps() {
        return menu.spout() != null && menu.spout().sigil() == Sigil.KEEP;
    }

    private boolean makes() {
        return menu.spout() != null && menu.spout().sigil() == Sigil.MAKE;
    }

    /** An Engine needs no showing. */
    private boolean atEngine() {
        return menu.spout().engine() != null;
    }

    @Nullable
    private Portion portion(int number) {
        SpoutBlockEntity spout = menu.spout();
        int gives = number - SpoutBlockEntity.MAX_TAKES;
        return spout == null || number >= SpoutMenu.STOCK ? null : gives < 0 ? number < spout.takes().size() ? spout.takes().get(number) : null
                : gives < spout.gives().size() ? spout.gives().get(gives) : null;
    }

    private int named() {
        return makes() ? atEngine() ? 0 : SpoutBlockEntity.MAX_TAKES : keeps() ? 1 : SpoutBlockEntity.MAX_CHOICES;
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /** The cell of a row at {@code rowY} that lies under the cursor, or -1. */
    private int cell(int rowY, int cells, double x, double y) {
        return isHovering(SpoutMenu.LEFT, rowY, cells * SpoutMenu.CELL - 2, 16, x, y)
                ? Math.clamp((int) (x - leftPos - SpoutMenu.LEFT) / SpoutMenu.CELL, 0, cells - 1) : -1;
    }

    /** Which of the numbers a button that names an item stands for, or -1. */
    private static int number(int button) {
        return button < 0 ? -1 : button < SpoutBlockEntity.MAX_TAKES ? button
                : button >= SpoutMenu.FIRST_GIVES ? button - SpoutMenu.FIRST_GIVES + SpoutBlockEntity.MAX_TAKES : -1;
    }

    private List<Holder<IAspect>> aspects() {
        return keeps() || makes() ? List.of() : SpoutMenu.aspectsOf(menu.getCarried());
    }

    /** What a click there would press, or -1. */
    private int button(double x, double y) {
        if (isHovering(SpoutMenu.LEFT, SIGIL_Y, 16, 16, x, y)) {
            return SpoutMenu.SIGIL;
        }
        int cell = named() == 0 ? -1 : cell(NAMED_Y, named(), x, y);
        if (cell >= 0) {
            return cell;
        }
        if (makes()) {
            int gives = cell(LOWER_Y, SpoutBlockEntity.MAX_GIVES, x, y);
            return gives < 0 ? -1 : SpoutMenu.FIRST_GIVES + gives;
        }
        int aspect = keeps() ? -1 : cell(LOWER_Y, SpoutMenu.ASPECTS, x, y);
        return aspect >= 0 && aspect < aspects().size() ? SpoutMenu.FIRST_ASPECT + aspect : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int pressed = button(x, y);
        if (makes() && pressed != SpoutMenu.SIGIL && menu.getCarried().isEmpty()) {
            if (isHovering(STOCK_X, LOWER_Y - 1, STOCK_WIDTH, SpoutMenu.CELL, x, y)) {
                selected = SpoutMenu.STOCK;
                return true;
            }
            int number = number(pressed);
            if (number >= 0) {
                selected = portion(number) == null ? selected : number;
                return true;
            }
        }
        if (pressed >= 0) {
            press(pressed);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        SpoutBlockEntity spout = menu.spout();
        if (spout == null) {
            return;
        }
        int button = button(mouseX, mouseY);
        if (makes() && button != SpoutMenu.SIGIL) {
            renderMakingHint(graphics, button, mouseX, mouseY);
        } else if (button >= SpoutMenu.FIRST_ASPECT) {
            graphics.renderTooltip(font, AspectComponents.name(aspects().get(button - SpoutMenu.FIRST_ASPECT)), mouseX, mouseY);
        } else if (!menu.getCarried().isEmpty()) {
            return;
        } else if (button == SpoutMenu.SIGIL) {
            if (spout.sigil() == null) {
                hint(graphics, "sigil", mouseX, mouseY);
            } else {
                graphics.renderTooltip(font, new ItemStack(SigilItem.of(spout.sigil())), mouseX, mouseY);
            }
        } else if (button >= 0 && button < spout.choices().size()) {
            Choice choice = spout.choices().get(button);
            if (choice.item() != null) {
                graphics.renderTooltip(font, choice.item().toStack(1), mouseX, mouseY);
            } else {
                graphics.renderTooltip(font, AspectComponents.name(choice.aspect()), mouseX, mouseY);
            }
        } else if (button >= 0) {
            hint(graphics, "name", mouseX, mouseY);
        } else if (!keeps() && cell(LOWER_Y, SpoutMenu.ASPECTS, mouseX, mouseY) >= 0) {
            hint(graphics, "aspect", mouseX, mouseY);
        }
    }

    private void renderMakingHint(GuiGraphics graphics, int button, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        int number = number(button);
        Portion portion = portion(number < 0 ? SpoutMenu.STOCK : number);
        if (portion != null) {
            graphics.renderTooltip(font, portion.item().toStack(1), mouseX, mouseY);
        } else if (number >= 0) {
            hint(graphics, number < SpoutBlockEntity.MAX_TAKES ? "takes" : atEngine() ? "stocks" : "gives", mouseX, mouseY);
        } else if (isHovering(STOCK_X, LOWER_Y - 1, STOCK_WIDTH, SpoutMenu.CELL, mouseX, mouseY)) {
            hint(graphics, "stock", mouseX, mouseY);
        }
    }

    private void hint(GuiGraphics graphics, String key, int mouseX, int mouseY) {
        graphics.renderTooltip(font, font.split(Component.translatable("screen.thaumation.spout." + key + ".hint"), 160), mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        SpoutBlockEntity spout = menu.spout();
        if (spout == null) {
            return;
        }
        int x = leftPos + SpoutMenu.LEFT;
        if (makes()) {
            renderMaking(graphics, x, mouseX, mouseY);
            return;
        }
        graphics.blit(TEXTURE, x - 1, topPos + NAMED_Y - 1, WELLS_U, WELLS_V, named() * SpoutMenu.CELL, SpoutMenu.CELL);
        if (spout.sigil() != null) {
            graphics.renderFakeItem(new ItemStack(SigilItem.of(spout.sigil())), x, topPos + SIGIL_Y);
        }
        for (int i = 0; i < spout.choices().size(); i++) {
            Choice choice = spout.choices().get(i);
            if (choice.item() != null) {
                graphics.renderFakeItem(choice.item().toStack(1), x + i * SpoutMenu.CELL, topPos + NAMED_Y);
            } else {
                AspectRendering.renderGui(graphics, font, x + i * SpoutMenu.CELL, topPos + NAMED_Y, choice.aspect(), 0);
            }
        }
        if (!keeps()) {
            graphics.blit(TEXTURE, x - 1, topPos + LOWER_Y - 1, WELLS_U, WELLS_V, ROW, SpoutMenu.CELL);
            List<Holder<IAspect>> aspects = aspects();
            for (int i = 0; i < aspects.size(); i++) {
                AspectRendering.renderGui(graphics, font, x + i * SpoutMenu.CELL, topPos + LOWER_Y, aspects.get(i), 0);
            }
        }
        int hovered = button(mouseX, mouseY);
        if (hovered == SpoutMenu.SIGIL) {
            highlight(graphics, x, topPos + SIGIL_Y);
        } else if (hovered >= SpoutMenu.FIRST_ASPECT) {
            highlight(graphics, x + (hovered - SpoutMenu.FIRST_ASPECT) * SpoutMenu.CELL, topPos + LOWER_Y);
        } else if (hovered >= 0) {
            highlight(graphics, x + hovered * SpoutMenu.CELL, topPos + NAMED_Y);
        }
    }

    private void renderMaking(GuiGraphics graphics, int x, int mouseX, int mouseY) {
        graphics.renderFakeItem(new ItemStack(SigilItem.of(Sigil.MAKE)), x, topPos + SIGIL_Y);
        if (named() > 0) {
            graphics.blit(TEXTURE, x - 1, topPos + NAMED_Y - 1, WELLS_U, WELLS_V, ROW, SpoutMenu.CELL);
        }
        graphics.blit(TEXTURE, x - 1, topPos + LOWER_Y - 1, WELLS_U, WELLS_V, SpoutBlockEntity.MAX_GIVES * SpoutMenu.CELL, SpoutMenu.CELL);
        int hovered = button(mouseX, mouseY);
        for (int number = atEngine() ? SpoutBlockEntity.MAX_TAKES : 0; number < SpoutMenu.STOCK; number++) {
            boolean goesIn = number < SpoutBlockEntity.MAX_TAKES;
            int cellX = x + (goesIn ? number : number - SpoutBlockEntity.MAX_TAKES) * SpoutMenu.CELL;
            int cellY = topPos + (goesIn ? NAMED_Y : LOWER_Y);
            Portion portion = portion(number);
            if (portion != null) {
                ItemStack stack = portion.item().toStack(1);
                graphics.renderFakeItem(stack, cellX, cellY);
                graphics.renderItemDecorations(font, stack, cellX, cellY, portion.count() == 1 ? "" : Integer.toString(portion.count()));
            }
            if (number == selected) {
                graphics.renderOutline(cellX - 1, cellY - 1, SpoutMenu.CELL, SpoutMenu.CELL, SELECTED);
            }
            if (number == number(hovered)) {
                highlight(graphics, cellX, cellY);
            }
        }
        if (hovered == SpoutMenu.SIGIL) {
            highlight(graphics, x, topPos + SIGIL_Y);
        }
        int stockX = leftPos + STOCK_X;
        graphics.fill(stockX, topPos + LOWER_Y - 1, stockX + STOCK_WIDTH, topPos + LOWER_Y + SpoutMenu.CELL - 1, 0xFFC4AC80);
        graphics.renderOutline(stockX, topPos + LOWER_Y - 1, STOCK_WIDTH, SpoutMenu.CELL, selected == SpoutMenu.STOCK ? SELECTED : 0xFF5C442E);
        String stock = Integer.toString(menu.spout().stock());
        graphics.drawString(font, stock, stockX + (STOCK_WIDTH - font.width(stock)) / 2, topPos + LOWER_Y + 4, TEXT, false);
    }

    /** What keeps it stands in the place of the Sigil's word, as there is no room below. */
    private void renderMakingLabels(GuiGraphics graphics, SpoutBlockEntity spout) {
        Wait wait = spout.waitsFor();
        Component word = wait == Wait.NOTHING ? Component.translatable("tooltip.thaumation.sigil_make") : wait.message();
        int width = imageWidth - SIGIL_TEXT_X - SpoutMenu.LEFT;
        graphics.drawWordWrap(font, word, SIGIL_TEXT_X, SIGIL_Y + (16 - font.wordWrapHeight(word, width)) / 2, width, wait.calls() ? TEXT_TROUBLE : TEXT);
        if (atEngine()) {
            graphics.drawWordWrap(font, Component.translatable("screen.thaumation.spout.learns"), 8, NAMED_TEXT_Y, TEXT_WIDTH, TEXT);
        } else {
            graphics.drawString(font, Component.translatable("screen.thaumation.spout.takes"), 8, NAMED_TEXT_Y, TEXT, false);
        }
        graphics.drawString(font, Component.translatable(atEngine() ? "screen.thaumation.spout.stocks" : "screen.thaumation.spout.gives"), 8, LOWER_TEXT_Y, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.thaumation.spout.stock"), STOCK_X, LOWER_TEXT_Y, TEXT, false);
        Portion portion = portion(selected);
        String count = Integer.toString(portion == null ? spout.stock() : portion.count());
        graphics.drawString(font, count, COUNT_X - font.width(count) / 2, MAKE_STEP_Y + 4, TEXT, false);
    }

    private static void highlight(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 16, y + 16, ABOVE_ITEMS, HOVER);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(title, imageWidth - 16)), 8, 7, TEXT, false);
        SpoutBlockEntity spout = menu.spout();
        if (spout == null) {
            return;
        }
        if (makes()) {
            renderMakingLabels(graphics, spout);
            return;
        }
        Component word = spout.sigil() == null ? Wait.NO_SIGIL.message()
                : Component.translatable("tooltip.thaumation.sigil_" + spout.sigil().getSerializedName());
        int width = imageWidth - SIGIL_TEXT_X - SpoutMenu.LEFT;
        graphics.drawWordWrap(font, word, SIGIL_TEXT_X, SIGIL_Y + (16 - font.wordWrapHeight(word, width)) / 2, width, TEXT);
        graphics.drawString(font, Component.translatable("screen.thaumation.spout.named"), 8, NAMED_TEXT_Y, TEXT, false);
        graphics.drawString(font, Component.translatable(keeps() ? "screen.thaumation.engine.keep" : "screen.thaumation.spout.aspects"),
                8, LOWER_TEXT_Y, TEXT, false);
        if (keeps()) {
            String amount = Integer.toString(spout.amount());
            graphics.drawString(font, amount, COUNT_X - font.width(amount) / 2, LOWER_Y + 4, TEXT, false);
        }
        Wait wait = spout.waitsFor();
        if (wait != Wait.NOTHING && wait != Wait.NO_SIGIL) {
            graphics.drawWordWrap(font, wait.message(), 8, STATE_Y, TEXT_WIDTH, wait.calls() ? TEXT_TROUBLE : TEXT);
        } else if (spout.sigil() == Sigil.DRAW && spout.choices().isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable("screen.thaumation.spout.draws_all"), 8, STATE_Y, TEXT_WIDTH, TEXT);
        } else if (spout.sigil() == Sigil.OFFER && spout.choices().isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable("screen.thaumation.spout.offers_all"), 8, STATE_Y, TEXT_WIDTH, TEXT);
        }
    }
}
