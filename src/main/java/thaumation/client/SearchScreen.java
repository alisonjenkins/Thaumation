package thaumation.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Thaumation;
import thaumation.menu.SearchActionPayload;
import thaumation.menu.SearchActionPayload.Action;
import thaumation.menu.SearchMenu;
import thaumation.storage.ItemKey;
import thaumation.stream.Sigil;

/** A screen that finds a kind by its name: rows of kinds above, with the player's own slots below. */
public abstract class SearchScreen<M extends SearchMenu> extends AbstractContainerScreen<M> {
    private static final int COLUMNS = 9;
    private static final int CELL = 18;
    static final int GRID_X = 8;
    private static final int GRID_Y = 21;
    private static final int BAR_X = 175;
    private static final int BAR_WIDTH = 12;
    private static final int THUMB_HEIGHT = 15;
    private static final int THUMB_U = 200;
    static final int TEXT = 0x4A3424;
    private static final int ABOVE_ITEMS = 200;
    private static final int DIGIT_HEIGHT = 8;
    private static final ResourceLocation OFFER = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/sigil_offer.png");
    private static final int MARK = 8;
    private static final int MARK_SOURCE = 64;

    private static final ResourceLocation MAKE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/sigil_make.png");
    private static final int NOT_HELD = Integer.MIN_VALUE;

    /** @param makes the id by which it can be asked for, or 0 */
    private record Kind(int id, ItemStack stack, String name, int makes) {
    }

    private final ResourceLocation texture;
    private final String amountKey;
    private final int rows;
    private final int barHeight;

    private EditBox search;
    private List<Kind> kinds = List.of();
    private int seen = -1;
    private String seenQuery = "";
    private int firstRow;
    private boolean onlyMakeable;
    private boolean scrolling;
    private boolean pressedInGrid;

    /** {@code amountKey} tells how much of a kind there is. */
    SearchScreen(M menu, Inventory inventory, Component title, ResourceLocation texture, String amountKey, int rows, int height) {
        super(menu, inventory, title);
        this.texture = texture;
        this.amountKey = amountKey;
        this.rows = rows;
        barHeight = rows * CELL - 2;
        imageWidth = 195;
        imageHeight = height;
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
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        if (menu.shownRevision() == seen && query.equals(seenQuery)) {
            return;
        }
        if (!query.equals(seenQuery)) {
            firstRow = 0;
        }
        seen = menu.shownRevision();
        seenQuery = query;
        Map<ItemKey, Integer> makeable = new LinkedHashMap<>();
        menu.makeable().forEach((id, stack) -> makeable.put(ItemKey.of(stack), id));
        List<Kind> found = new ArrayList<>();
        for (Map.Entry<Integer, ItemStack> e : menu.shown().entrySet()) {
            String name = e.getValue().getHoverName().getString().toLowerCase(Locale.ROOT);
            if (!menu.amounts().containsKey(e.getKey())) {
                continue;
            }
            Integer makes = makeable.remove(ItemKey.of(e.getValue()));
            if (name.contains(query) && (makes != null || !onlyMakeable)) {
                found.add(new Kind(e.getKey(), e.getValue(), name, makes == null ? 0 : makes));
            }
        }
        makeable.forEach((key, id) -> {
            ItemStack stack = key.toStack(1);
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (name.contains(query)) {
                found.add(new Kind(NOT_HELD, stack, name, id));
            }
        });
        found.sort(Comparator.comparing(Kind::name).thenComparing(Kind::id));
        kinds = found;
        firstRow = Math.min(firstRow, lastFirstRow());
    }

    /** Shows only what can be made, and a touch then asks for it. */
    final void onlyMakeable(boolean only) {
        onlyMakeable = only;
        firstRow = 0;
        seen = -1;
    }

    final boolean onlyMakeable() {
        return onlyMakeable;
    }

    /** The player wants this made. */
    protected void askFor(int id, ItemStack stack) {
    }

    private int lastFirstRow() {
        return Math.max(0, Mth.positiveCeilDiv(kinds.size(), COLUMNS) - rows);
    }

    private boolean overGrid(double x, double y) {
        return isHovering(GRID_X, GRID_Y, COLUMNS * CELL - 2, rows * CELL - 2, x, y);
    }

    /** The place in {@link #kinds} under the pointer, or -1. */
    private int kindAt(double x, double y) {
        if (!overGrid(x, y)) {
            return -1;
        }
        int column = Mth.clamp((int) (x - leftPos - GRID_X) / CELL, 0, COLUMNS - 1);
        int row = Mth.clamp((int) (y - topPos - GRID_Y) / CELL, 0, rows - 1);
        int index = (firstRow + row) * COLUMNS + column;
        return index < kinds.size() ? index : -1;
    }

    /** The stored kind under the mouse and where its cell lies, for mods that answer keys pressed over an item. */
    public final <T> Optional<T> underMouse(double x, double y, BiFunction<ItemStack, Rect2i, Optional<T>> use) {
        int at = kindAt(x, y);
        if (at < 0) {
            return Optional.empty();
        }
        int place = at - firstRow * COLUMNS;
        return use.apply(kinds.get(at).stack, new Rect2i(leftPos + GRID_X + place % COLUMNS * CELL,
                topPos + GRID_Y + place / COLUMNS * CELL, CELL, CELL));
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
            if (kind.id != NOT_HELD) {
                lines.add(Component.translatable(menu.elsewhere(kind.id) ? "screen.thaumation.elsewhere" : amountKey, whole(menu.amounts().getOrDefault(kind.id, 0L)))
                        .withStyle(ChatFormatting.GRAY));
            }
            if (kind.makes != 0) {
                lines.add(Component.translatable("screen.thaumation.makeable").withColor(Sigil.MAKE.colour()));
            }
            graphics.renderTooltip(font, lines, kind.stack.getTooltipImage(), kind.stack, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int last = lastFirstRow();
        int travel = last == 0 ? 0 : (barHeight - THUMB_HEIGHT) * firstRow / last;
        graphics.blit(texture, leftPos + BAR_X, topPos + GRID_Y + travel, THUMB_U, last == 0 ? THUMB_HEIGHT : 0, BAR_WIDTH, THUMB_HEIGHT);
        int first = firstRow * COLUMNS;
        for (int i = first; i < Math.min(kinds.size(), first + rows * COLUMNS); i++) {
            Kind kind = kinds.get(i);
            int x = leftPos + GRID_X + (i - first) % COLUMNS * CELL;
            int y = topPos + GRID_Y + (i - first) / COLUMNS * CELL;
            graphics.renderItem(kind.stack, x, y);
            graphics.renderItemDecorations(font, kind.stack, x, y, "");
            if (kind.id != NOT_HELD) {
                drawAmount(graphics, menu.amounts().getOrDefault(kind.id, 0L), x, y);
                if (menu.elsewhere(kind.id)) {
                    mark(graphics, OFFER, Sigil.OFFER, x, y);
                }
            }
            if (kind.makes != 0) {
                mark(graphics, MAKE, Sigil.MAKE, x + CELL - 2 - MARK, y);
            }
        }
        int hovered = kindAt(mouseX, mouseY);
        if (hovered >= 0) {
            renderSlotHighlight(graphics, leftPos + GRID_X + (hovered - first) % COLUMNS * CELL,
                    topPos + GRID_Y + (hovered - first) / COLUMNS * CELL, 0);
        }
    }

    /** A Sigil on a dark ground, in a corner that holds no number. */
    private static void mark(GuiGraphics graphics, ResourceLocation sign, Sigil sigil, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE_ITEMS);
        graphics.fill(x, y, x + MARK, y + MARK, 0xB0201028);
        int colour = sigil.colour();
        graphics.setColor((colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F, 1);
        graphics.blit(sign, x, y, MARK, MARK, 0, 0, MARK_SOURCE, MARK_SOURCE, MARK_SOURCE, MARK_SOURCE);
        graphics.setColor(1, 1, 1, 1);
        graphics.pose().popPose();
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
    }

    static String whole(long amount) {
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
        PacketDistributor.sendToServer(new SearchActionPayload(menu.containerId, action, kind));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!search.isMouseOver(x, y)) {
            setFocused(null);
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            search.setValue("");
            setFocused(search);
            return true;
        }
        if (isHovering(BAR_X, GRID_Y, BAR_WIDTH, barHeight, x, y)) {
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
            ask(one ? Action.STORE_ONE : Action.STORE_STACK, SearchActionPayload.NO_KIND);
        } else if (at >= 0 && kinds.get(at).makes != 0 && (onlyMakeable || kinds.get(at).id == NOT_HELD)) {
            askFor(kinds.get(at).makes, kinds.get(at).stack);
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
        double along = (y - topPos - GRID_Y - THUMB_HEIGHT / 2.0) / (barHeight - THUMB_HEIGHT);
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
