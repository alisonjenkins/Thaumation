package thaumation.stream;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;

/** Only the player's own things are slots here: a click names what the cursor holds and takes nothing, a Sigil aside. */
public final class SpoutMenu extends AbstractContainerMenu {
    public static final int CELL = 18;
    public static final int LEFT = 8;
    public static final int INVENTORY_Y = 132;
    /** What a button adds to the number to keep. Buttons 0 to 8 name the cursor's item in that place. */
    public static final int[] STEPS = {-64, -10, -1, 1, 10, 64};
    public static final int FIRST_STEP = SpoutBlockEntity.MAX_CHOICES;
    public static final int SIGIL = FIRST_STEP + STEPS.length;
    /** From here on, the aspects of the cursor's item, the strongest first. */
    public static final int FIRST_ASPECT = SIGIL + 1;
    public static final int ASPECTS = 9;
    /** For the Sigil of Making: what comes out. Buttons 0 to 8 name what goes in. */
    public static final int FIRST_GIVES = FIRST_ASPECT + ASPECTS;
    /** From here on, a row of {@link #STEPS} for each of the {@link #NUMBERS}: what goes in, what comes out, and what to have in stock. */
    public static final int FIRST_NUMBER = FIRST_GIVES + SpoutBlockEntity.MAX_GIVES;
    public static final int STOCK = SpoutBlockEntity.MAX_TAKES + SpoutBlockEntity.MAX_GIVES;
    public static final int NUMBERS = STOCK + 1;

    private static final int COLUMNS = 9;

    @Nullable
    private final SpoutBlockEntity spout;

    public SpoutMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(Thaumation.SPOUT_MENU.get(), containerId);
        spout = inventory.player.level().getBlockEntity(pos) instanceof SpoutBlockEntity found ? found : null;
        for (int i = 0; i < 4 * COLUMNS; i++) {
            boolean hotbar = i < COLUMNS;
            addSlot(new Slot(inventory, i, LEFT + i % COLUMNS * CELL, INVENTORY_Y + (hotbar ? 58 : (i / COLUMNS - 1) * CELL)));
        }
    }

    /** What an item can be named by, the same on both sides. */
    public static List<Holder<IAspect>> aspectsOf(ItemStack stack) {
        return stack.isEmpty() ? List.of()
                : AspectIndexAccess.of(stack).sortedByAmount().stream().limit(ASPECTS).<Holder<IAspect>>map(AspectInstance::aspect).toList();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (spout == null || !(player instanceof ServerPlayer toucher) || button < 0) {
            return false;
        }
        if (spout.sigil() == Sigil.MAKE && button != SIGIL) {
            return teach(toucher, button);
        }
        if (button < FIRST_STEP) {
            name(toucher, button);
        } else if (button < SIGIL) {
            spout.setAmount(toucher, spout.amount() + STEPS[button - FIRST_STEP]);
        } else if (button == SIGIL) {
            changeSigil(toucher);
        } else {
            List<Holder<IAspect>> aspects = aspectsOf(getCarried());
            if (spout.sigil() == Sigil.KEEP || button - FIRST_ASPECT >= aspects.size()) {
                return false;
            }
            add(toucher, spout.choices().size(), Choice.of(aspects.get(button - FIRST_ASPECT)));
        }
        return true;
    }

    private boolean teach(ServerPlayer player, int button) {
        List<Portion> takes = new ArrayList<>(spout.takes());
        List<Portion> gives = new ArrayList<>(spout.gives());
        int stock = spout.stock();
        if (button < SpoutBlockEntity.MAX_TAKES) {
            put(takes, button);
        } else if (button >= FIRST_GIVES && button < FIRST_NUMBER) {
            put(gives, button - FIRST_GIVES);
        } else if (button >= FIRST_NUMBER && button < FIRST_NUMBER + NUMBERS * STEPS.length) {
            int number = (button - FIRST_NUMBER) / STEPS.length;
            int step = STEPS[(button - FIRST_NUMBER) % STEPS.length];
            if (number == STOCK) {
                stock = Math.clamp(stock + step, 0, SpoutBlockEntity.MAX_AMOUNT);
            } else if (number < SpoutBlockEntity.MAX_TAKES) {
                count(takes, number, step);
            } else {
                count(gives, number - SpoutBlockEntity.MAX_TAKES, step);
            }
        } else {
            return false;
        }
        spout.setMaking(player, takes, gives, stock);
        return true;
    }

    /** As many as the cursor holds. An item stands in a row once. */
    private void put(List<Portion> row, int cell) {
        if (getCarried().isEmpty()) {
            return;
        }
        Portion portion = new Portion(ItemKey.of(getCarried()), getCarried().getCount());
        int there = -1;
        for (int i = 0; i < row.size(); i++) {
            there = row.get(i).item().equals(portion.item()) ? i : there;
        }
        if (there >= 0) {
            row.set(there, portion);
        } else if (cell < row.size()) {
            row.set(cell, portion);
        } else {
            row.add(portion);
        }
    }

    /** One that goes below 1 is gone. */
    private static void count(List<Portion> row, int cell, int step) {
        if (cell < row.size()) {
            Portion portion = row.get(cell);
            int count = Math.min(portion.count() + step, SpoutBlockEntity.MAX_PORTION);
            if (count < 1) {
                row.remove(cell);
            } else {
                row.set(cell, new Portion(portion.item(), count));
            }
        }
    }

    private void name(ServerPlayer player, int cell) {
        if (!getCarried().isEmpty()) {
            add(player, spout.sigil() == Sigil.KEEP ? 0 : cell, Choice.of(ItemKey.of(getCarried())));
        } else if (cell < spout.choices().size()) {
            List<Choice> choices = new ArrayList<>(spout.choices());
            choices.remove(cell);
            spout.setChoices(player, choices);
        }
    }

    private void add(ServerPlayer player, int cell, Choice choice) {
        List<Choice> choices = new ArrayList<>(spout.choices());
        if (choices.contains(choice)) {
            return;
        }
        if (cell < choices.size()) {
            choices.set(cell, choice);
        } else if (choices.size() < SpoutBlockEntity.MAX_CHOICES) {
            choices.add(choice);
        }
        spout.setChoices(player, choices);
    }

    private void changeSigil(ServerPlayer player) {
        ItemStack carried = getCarried();
        if (carried.getItem() instanceof SigilItem item) {
            if (item.sigil() == spout.sigil()) {
                return;
            }
            SpoutBlock.giveSigil(player, spout);
            spout.setSigil(player, item.sigil());
            carried.shrink(1);
        } else if (carried.isEmpty() && spout.sigil() != null) {
            setCarried(new ItemStack(SigilItem.of(spout.sigil())));
            spout.setSigil(player, null);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Nullable
    public SpoutBlockEntity spout() {
        return spout;
    }

    @Override
    public boolean stillValid(Player player) {
        return spout != null && Container.stillValidBlockEntity(spout, player);
    }
}
