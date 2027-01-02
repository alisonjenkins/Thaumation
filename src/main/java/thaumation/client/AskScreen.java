package thaumation.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import thaumation.menu.EddyMenu;
import thaumation.menu.MakingActionPayload.Action;
import thaumation.menu.PlanPayload;
import thaumation.menu.PlanPayload.Answer;
import thaumation.menu.PlanPayload.Line;
import thaumation.menu.PlanPayload.Part;

/** How many, and how the storm would go about it. Nothing begins before the player says so. */
final class AskScreen extends PagedScreen {
    private static final int[] STEPS = {-64, -10, -1, 1, 10, 64};
    private static final int STEP_WIDTH = 32;
    private static final int STEPS_Y = 30;
    private static final int COUNT_WIDTH = 32;
    private static final int STATE_Y = 171;
    private static final int MOST = 1_000_000;
    private static final int PATIENCE = 60;

    private final int id;
    private final ItemStack stack;
    private int amount = 1;
    private Button begin;
    private int waited;

    AskScreen(Screen parent, EddyMenu menu, int id, ItemStack stack) {
        super(parent, menu, stack.getHoverName());
        this.id = id;
        this.stack = stack;
        ask();
    }

    private void ask() {
        menu.making().forgetPlan();
        waited = 0;
        send(Action.PLAN, id, amount);
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < STEPS.length; i++) {
            int step = STEPS[i];
            addRenderableWidget(Button.builder(Component.literal(step > 0 ? "+" + step : "\u2212" + -step), pressed -> {
                // From 1, ten more are wanted to make ten.
                amount = Math.clamp(amount == 1 && step > 1 ? step : amount + step, 1, MOST);
                ask();
            }).bounds(left + LEFT + i * STEP_WIDTH + (i >= STEPS.length / 2 ? COUNT_WIDTH : 0), top + STEPS_Y, STEP_WIDTH - 2, BUTTON).build());
        }
        begin = addRenderableWidget(Button.builder(Component.translatable("screen.thaumation.making.begin"), pressed -> agree())
                .bounds(left + LEFT, top + BOTTOM, 100, BUTTON).build());
        begin.active = false;
    }

    private void agree() {
        PlanPayload answer = answer();
        if (answer != null) {
            send(Action.BEGIN, answer.serial(), amount);
        }
    }

    /** What the storm has said about just this, or null. */
    private PlanPayload answer() {
        PlanPayload shown = menu.making().shown();
        return shown != null && shown.id() == id ? shown : null;
    }

    @Override
    public void tick() {
        PlanPayload answer = answer();
        if (answer != null && answer.answer() == Answer.BEGUN) {
            menu.making().forgetPlan();
            minecraft.setScreen(new JobsScreen(parent, menu));
            return;
        }
        // A server may allow fewer at once than were asked for, and then answers for those.
        if (answer != null && answer.amount() != amount && ++waited > PATIENCE) {
            amount = answer.amount();
        }
        begin.active = answer != null && answer.answer() == Answer.READY && answer.amount() == amount;
        super.tick();
    }

    private List<Line> lines() {
        PlanPayload answer = answer();
        return answer == null ? List.of() : answer.lines();
    }

    @Override
    int listTop() {
        return 56;
    }

    @Override
    int rowHeight() {
        return 19;
    }

    @Override
    int rowsShown() {
        return 6;
    }

    @Override
    int rows() {
        return lines().size();
    }

    @Override
    void renderRow(GuiGraphics graphics, int row, int x, int y) {
        Line line = lines().get(row);
        graphics.renderFakeItem(line.stack(), x, y);
        Component name = line.stack().getHoverName();
        String count = SearchScreen.whole(line.count());
        Component text = switch (line.part()) {
            case LACKS -> Component.translatable("screen.thaumation.making.lacks", count, name);
            case MAKES -> Component.translatable("screen.thaumation.making.makes", count, name, line.where());
            case TAKES -> Component.translatable("screen.thaumation.making.takes", count, name);
        };
        line(graphics, text, x + 20, y + 4, WIDTH - 2 * LEFT - 20 - BUTTON - 4, line.part() == Part.LACKS ? TEXT_TROUBLE : TEXT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.renderFakeItem(stack, left + LEFT, top + 9);
        line(graphics, title, left + LEFT + 20, top + 13, WIDTH - 2 * LEFT - 20, TEXT);
        String count = Integer.toString(amount);
        graphics.drawString(font, count, left + LEFT + STEPS.length / 2 * STEP_WIDTH + (COUNT_WIDTH - 2 - font.width(count)) / 2, top + STEPS_Y + 6, TEXT, false);
        PlanPayload answer = answer();
        boolean changed = menu.making().changed();
        String state = changed ? "changed" : answer == null || answer.amount() != amount || answer.answer() == Answer.BEGUN ? "thinks"
                : answer.answer().name().toLowerCase(Locale.ROOT);
        graphics.drawWordWrap(font, Component.translatable("screen.thaumation.making." + state), left + LEFT, top + STATE_Y, WIDTH - 2 * LEFT,
                state.equals("thinks") || state.equals("ready") ? TEXT : TEXT_TROUBLE);
    }
}
