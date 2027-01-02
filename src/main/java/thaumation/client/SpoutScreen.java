package thaumation.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Thaumation;
import thaumation.stream.Choice;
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

    private final List<Button> steps = new ArrayList<>();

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
            int button = SpoutMenu.FIRST_STEP + i;
            steps.add(addRenderableWidget(Button.builder(Component.literal(step > 0 ? "+" + step : "\u2212" + -step), pressed -> press(button))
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
        steps.forEach(step -> step.visible = keeps());
    }

    private boolean keeps() {
        return menu.spout() != null && menu.spout().sigil() == Sigil.KEEP;
    }

    private int named() {
        return keeps() ? 1 : SpoutBlockEntity.MAX_CHOICES;
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /** The cell of a row at {@code rowY} that lies under the cursor, or -1. */
    private int cell(int rowY, int cells, double x, double y) {
        return isHovering(SpoutMenu.LEFT, rowY, cells * SpoutMenu.CELL - 2, 16, x, y)
                ? Math.clamp((int) (x - leftPos - SpoutMenu.LEFT) / SpoutMenu.CELL, 0, cells - 1) : -1;
    }

    private List<Holder<IAspect>> aspects() {
        return keeps() ? List.of() : SpoutMenu.aspectsOf(menu.getCarried());
    }

    /** What a click there would press, or -1. */
    private int button(double x, double y) {
        if (isHovering(SpoutMenu.LEFT, SIGIL_Y, 16, 16, x, y)) {
            return SpoutMenu.SIGIL;
        }
        int cell = cell(NAMED_Y, named(), x, y);
        if (cell >= 0) {
            return cell;
        }
        int aspect = keeps() ? -1 : cell(LOWER_Y, SpoutMenu.ASPECTS, x, y);
        return aspect >= 0 && aspect < aspects().size() ? SpoutMenu.FIRST_ASPECT + aspect : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int pressed = button(x, y);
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
        if (button >= SpoutMenu.FIRST_ASPECT) {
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

    private static void highlight(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 16, y + 16, ABOVE_ITEMS, HOVER);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 7, TEXT, false);
        SpoutBlockEntity spout = menu.spout();
        if (spout == null) {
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
