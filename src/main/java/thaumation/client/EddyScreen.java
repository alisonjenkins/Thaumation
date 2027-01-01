package thaumation.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Thaumation;
import thaumation.menu.EddyActionPayload;
import thaumation.menu.EddyActionPayload.Action;
import thaumation.menu.EddyMenu;

@IPNPlayerSideOnly
public final class EddyScreen extends AbstractContainerScreen<EddyMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/eddy_heart.png");
    private static final int COLUMNS = 9;
    private static final int ROWS = 5;
    private static final int CELL = 18;
    private static final int GRID_X = 8;
    private static final int GRID_Y = 21;
    private static final int BAR_X = 175;
    private static final int BAR_WIDTH = 12;
    private static final int BAR_HEIGHT = ROWS * CELL - 2;
    private static final int THUMB_HEIGHT = 15;
    private static final int THUMB_U = 200;
    private static final int TEXT = 0x4A3424;
    private static final int TEXT_FULL = 0x9C2A1E;
    private static final int ABOVE_ITEMS = 200;
    private static final int DIGIT_HEIGHT = 8;

    private record Kind(int id, ItemStack stack, String name) {
    }

    private EditBox search;
    private List<Kind> kinds = List.of();
    private int seenAmounts = -1;
    private int seenItems = -1;
    private String seenQuery = "";
    private int firstRow;
    private boolean scrolling;
    private boolean pressedInGrid;

    public EddyScreen(EddyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 195;
        imageHeight = 220;
    }

    @Override
    protected void init() {
        super.init();
        String query = search == null ? "" : search.getValue();
        Component hint = Component.translatable("screen.thaumation.search");
        search = new EditBox(font, leftPos + 92, topPos + 7, 78, 10, hint);
        search.setBordered(false);
        search.setHint(hint);
        search.setValue(query);
        addRenderableWidget(search);
    }

    private void refresh() {
        int items = menu.storm() == null ? 0 : menu.storm().shownRevision();
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        if (items == seenItems && menu.revision() == seenAmounts && query.equals(seenQuery)) {
            return;
        }
        if (!query.equals(seenQuery)) {
            firstRow = 0;
        }
        seenItems = items;
        seenAmounts = menu.revision();
        seenQuery = query;
        List<Kind> found = new ArrayList<>();
        if (menu.storm() != null) {
            for (Map.Entry<Integer, ItemStack> e : menu.storm().shown().entrySet()) {
                String name = e.getValue().getHoverName().getString().toLowerCase(Locale.ROOT);
                if (menu.amounts().containsKey(e.getKey()) && name.contains(query)) {
                    found.add(new Kind(e.getKey(), e.getValue(), name));
                }
            }
        }
        found.sort(Comparator.comparing(Kind::name).thenComparing(Kind::id));
        kinds = found;
        firstRow = Math.min(firstRow, lastFirstRow());
    }

    private int lastFirstRow() {
        return Math.max(0, Mth.positiveCeilDiv(kinds.size(), COLUMNS) - ROWS);
    }

    private boolean overGrid(double x, double y) {
        return isHovering(GRID_X, GRID_Y, COLUMNS * CELL - 2, ROWS * CELL - 2, x, y);
    }

    /** The place in {@link #kinds} under the pointer, or -1. */
    private int kindAt(double x, double y) {
        if (!overGrid(x, y)) {
            return -1;
        }
        int column = Mth.clamp((int) (x - leftPos - GRID_X) / CELL, 0, COLUMNS - 1);
        int row = Mth.clamp((int) (y - topPos - GRID_Y) / CELL, 0, ROWS - 1);
        int index = (firstRow + row) * COLUMNS + column;
        return index < kinds.size() ? index : -1;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        refresh();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        int at = kindAt(mouseX, mouseY);
        if (at >= 0 && menu.getCarried().isEmpty()) {
            Kind kind = kinds.get(at);
            List<Component> lines = new ArrayList<>(getTooltipFromContainerItem(kind.stack));
            lines.add(Component.translatable("screen.thaumation.held", whole(menu.amounts().getOrDefault(kind.id, 0L)))
                    .withStyle(ChatFormatting.GRAY));
            graphics.renderTooltip(font, lines, kind.stack.getTooltipImage(), kind.stack, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int last = lastFirstRow();
        int travel = last == 0 ? 0 : (BAR_HEIGHT - THUMB_HEIGHT) * firstRow / last;
        graphics.blit(TEXTURE, leftPos + BAR_X, topPos + GRID_Y + travel, THUMB_U, last == 0 ? THUMB_HEIGHT : 0, BAR_WIDTH, THUMB_HEIGHT);
        int first = firstRow * COLUMNS;
        for (int i = first; i < Math.min(kinds.size(), first + ROWS * COLUMNS); i++) {
            Kind kind = kinds.get(i);
            int x = leftPos + GRID_X + (i - first) % COLUMNS * CELL;
            int y = topPos + GRID_Y + (i - first) / COLUMNS * CELL;
            graphics.renderItem(kind.stack, x, y);
            graphics.renderItemDecorations(font, kind.stack, x, y, "");
            drawAmount(graphics, menu.amounts().getOrDefault(kind.id, 0L), x, y);
        }
        int hovered = kindAt(mouseX, mouseY);
        if (hovered >= 0) {
            renderSlotHighlight(graphics, leftPos + GRID_X + (hovered - first) % COLUMNS * CELL,
                    topPos + GRID_Y + (hovered - first) / COLUMNS * CELL, 0);
        }
    }

    private void drawAmount(GuiGraphics graphics, long amount, int x, int y) {
        if (amount == 1) {
            return;
        }
        String text = brief(amount);
        float scale = Math.min(1, 17f / font.width(text));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 17, y + 17, ABOVE_ITEMS);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, -font.width(text), -DIGIT_HEIGHT, 0xFFFFFF);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, GRID_X, 7, TEXT, false);
        int held = menu.amounts().size();
        drawLimit(graphics, "screen.thaumation.kinds", held, menu.limits().kinds(), 113);
        drawLimit(graphics, "screen.thaumation.amount", menu.total(), menu.limits().items(), 124);
    }

    private void drawLimit(GuiGraphics graphics, String key, long held, long limit, int y) {
        if (limit > 0) {
            graphics.drawString(font, Component.translatable(key, whole(held), whole(limit)), GRID_X, y, held < limit ? TEXT : TEXT_FULL, false);
        }
    }

    private static String whole(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    private static String brief(long amount) {
        if (amount < 1000) {
            return Long.toString(amount);
        }
        String units = "kMBTPE";
        int unit = 0;
        long tenths = amount / 100;
        while (tenths >= 10_000) {
            tenths /= 1000;
            unit++;
        }
        return (tenths < 100 && tenths % 10 != 0 ? tenths / 10 + "." + tenths % 10 : tenths / 10) + units.substring(unit, unit + 1);
    }

    private void ask(Action action, int kind) {
        PacketDistributor.sendToServer(new EddyActionPayload(menu.containerId, action, kind));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!search.isMouseOver(x, y)) {
            setFocused(null);
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            search.setValue("");
        }
        if (isHovering(BAR_X, GRID_Y, BAR_WIDTH, BAR_HEIGHT, x, y)) {
            scrolling = true;
            scrollTo(y);
            return true;
        }
        if (!overGrid(x, y) || button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT) {
            return super.mouseClicked(x, y, button);
        }
        pressedInGrid = true;
        boolean one = button == InputConstants.MOUSE_BUTTON_RIGHT;
        int at = kindAt(x, y);
        if (!menu.getCarried().isEmpty()) {
            ask(one ? Action.STORE_ONE : Action.STORE_STACK, EddyActionPayload.NO_KIND);
        } else if (at >= 0) {
            ask(one ? Action.TAKE_ONE : hasShiftDown() ? Action.TAKE_TO_INVENTORY : Action.TAKE_STACK, kinds.get(at).id);
        }
        return true;
    }

    /** What the press took may be on the cursor by now, and the release must not act on it. */
    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (scrolling || pressedInGrid) {
            scrolling = false;
            pressedInGrid = false;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        if (scrolling) {
            scrollTo(y);
        }
        return scrolling || pressedInGrid || super.mouseDragged(x, y, button, dragX, dragY);
    }

    private void scrollTo(double y) {
        double along = (y - topPos - GRID_Y - THUMB_HEIGHT / 2.0) / (BAR_HEIGHT - THUMB_HEIGHT);
        firstRow = Mth.clamp((int) Math.round(along * lastFirstRow()), 0, lastFirstRow());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!isHovering(0, 0, imageWidth, imageHeight, x, y)) {
            return super.mouseScrolled(x, y, scrollX, scrollY);
        }
        firstRow = Mth.clamp(firstRow - (int) Math.signum(scrollY), 0, lastFirstRow());
        return true;
    }

    /** While the search has the keyboard, the inventory key types a letter and does not close the screen. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (search.isFocused() && key != InputConstants.KEY_ESCAPE) {
            search.keyPressed(key, scan, modifiers);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
