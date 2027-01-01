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
