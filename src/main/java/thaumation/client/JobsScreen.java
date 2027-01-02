package thaumation.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import thaumation.menu.EddyMenu;
import thaumation.menu.JobsPayload.Row;
import thaumation.menu.MakingActionPayload.Action;

/** What the storm is having made, how far it is and what it waits for. */
final class JobsScreen extends PagedScreen {
    private static final int OFF_WIDTH = 54;
    private static final int OFF_X = WIDTH - LEFT - BUTTON - 3 - OFF_WIDTH;
    private static final int BAR_WIDTH = OFF_X - LEFT - 20 - 6;

    private final List<Button> callOff = new ArrayList<>();

    JobsScreen(Screen parent, EddyMenu menu) {
        super(parent, menu, Component.translatable("screen.thaumation.making.jobs"));
    }

    @Override
    protected void init() {
        callOff.clear();
        for (int i = 0; i < rowsShown(); i++) {
            int place = i;
            callOff.add(addRenderableWidget(Button.builder(Component.translatable("screen.thaumation.making.call_off"), pressed -> {
                int row = firstRow() + place;
                if (row < rows()) {
                    send(Action.CALL_OFF, menu.making().jobs().get(row).id(), 0);
                }
            }).bounds(left(), 0, OFF_WIDTH, BUTTON).build()));
        }
        super.init();
    }

    private int left() {
        return (width - WIDTH) / 2 + OFF_X;
    }

    @Override
    void pageTurned() {
        for (int i = 0; i < callOff.size(); i++) {
            int row = firstRow() + i;
            callOff.get(i).setY(top + listTop() + i * rowHeight() + 4);
            callOff.get(i).visible = row < rows() && !menu.making().jobs().get(row).ending();
        }
    }

    @Override
    int listTop() {
        return 26;
    }

    @Override
    int rowHeight() {
        return 40;
    }

    @Override
    int rowsShown() {
        return 4;
    }

    @Override
    int rows() {
        return menu.making().jobs().size();
    }

    @Override
    void renderRow(GuiGraphics graphics, int index, int x, int y) {
        Row row = menu.making().jobs().get(index);
        graphics.renderFakeItem(row.wanted(), x, y + 4);
        int text = x + 20;
        line(graphics, Component.translatable("screen.thaumation.making.made", SearchScreen.whole(row.parts().made()), SearchScreen.whole(row.amount()),
                row.wanted().getHoverName()), text, y + 1, BAR_WIDTH, TEXT);
        graphics.fill(text, y + 12, text + BAR_WIDTH, y + 17, 0xFF5C442E);
        graphics.fill(text + 1, y + 13, text + 1 + Math.round((BAR_WIDTH - 2) * Math.clamp(row.parts().progress(), 0, 1)), y + 16, 0xFF46C4CC);
        graphics.drawWordWrap(font, row.why(), text, y + 20, BAR_WIDTH, TEXT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(font, title, left + LEFT, top + 11, TEXT, false);
        if (rows() == 0) {
            line(graphics, Component.translatable("screen.thaumation.making.none"), left + LEFT, top + listTop() + 6, WIDTH - 2 * LEFT, TEXT);
        }
    }
}
