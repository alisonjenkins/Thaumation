package thaumation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;
import thaumation.menu.MakingActionPayload;

/**
 * A page that opens from the Heart's screen and leads back to it: a list, with large buttons to turn its pages,
 * as nothing here may ask for a drag or a second click.
 */
abstract class PagedScreen extends Screen {
    static final int WIDTH = 248;
    static final int HEIGHT = 220;
    static final int TEXT = 0x4A3424;
    static final int TEXT_TROUBLE = 0x9C2A1E;
    static final int LEFT = 10;
    static final int BUTTON = 20;
    static final int BOTTOM = HEIGHT - BUTTON - 9;
    private static final int TURN_X = WIDTH - BUTTON - 9;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/making.png");

    final Screen parent;
    final EddyMenu menu;
    int left;
    int top;
    private int page;
    private Button up;
    private Button down;

    PagedScreen(Screen parent, EddyMenu menu, Component title) {
        super(title);
        this.parent = parent;
        this.menu = menu;
    }

    /** Where the list begins, and how high its rows are and how many fit. */
    abstract int listTop();

    abstract int rowHeight();

    abstract int rowsShown();

    abstract int rows();

    abstract void renderRow(GuiGraphics graphics, int row, int x, int y);

    /** For buttons that belong to rows. */
    void pageTurned() {
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int bottom = top + listTop() + rowsShown() * rowHeight() - BUTTON;
        up = addRenderableWidget(Button.builder(Component.literal("\u25B2"), pressed -> turn(-1)).bounds(left + TURN_X, top + listTop(), BUTTON, BUTTON).build());
        down = addRenderableWidget(Button.builder(Component.literal("\u25BC"), pressed -> turn(1)).bounds(left + TURN_X, bottom, BUTTON, BUTTON).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), pressed -> onClose())
                .bounds(left + WIDTH - 89, top + BOTTOM, 80, BUTTON).build());
        turn(0);
    }

    private void turn(int by) {
        int last = Math.max(0, (rows() - 1) / rowsShown());
        page = Math.clamp(page + by, 0, last);
        up.visible = down.visible = last > 0;
        up.active = page > 0;
        down.active = page < last;
        pageTurned();
    }

    final int firstRow() {
        return page * rowsShown();
    }

    /** Ends with the container that it belongs to. */
    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.player.containerMenu != menu) {
            minecraft.setScreen(null);
            return;
        }
        turn(0);
    }

    final void send(MakingActionPayload.Action action, int id, int amount) {
        PacketDistributor.sendToServer(new MakingActionPayload(menu.containerId, action, id, amount));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        graphics.blit(TEXTURE, left, top, 0, 0, WIDTH, HEIGHT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < rowsShown() && firstRow() + i < rows(); i++) {
            renderRow(graphics, firstRow() + i, left + LEFT, top + listTop() + i * rowHeight());
        }
    }

    /** One line, shortened if it has to be. */
    final void line(GuiGraphics graphics, Component text, int x, int y, int most, int colour) {
        graphics.drawString(font, font.width(text) <= most ? text.getVisualOrderText()
                : Language.getInstance().getVisualOrder(font.ellipsize(text, most)), x, y, colour, false);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
