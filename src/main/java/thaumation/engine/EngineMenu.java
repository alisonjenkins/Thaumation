package thaumation.engine;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import thaumation.Config;
import thaumation.Thaumation;

/** The pattern is not slots: a click shows the Engine what the cursor holds and takes nothing. */
public final class EngineMenu extends AbstractContainerMenu {
    public static final int CELL = 18;
    public static final int GRID_Y = 28;
    public static final int PATTERN_X = 8;
    public static final int CELLS_X = 71;
    public static final int RESULTS_X = 134;
    public static final int CRYSTALS_Y = 88;
    public static final int INVENTORY_Y = 146;
    /** What a button adds to the number to keep. Buttons 0 to 8 show the cursor's item to that cell of the pattern. */
    public static final int[] STEPS = {-10, -1, 1, 10};
    public static final int FIRST_STEP = EssentiaEngineBlockEntity.CELLS;

    public static final int ROUSE = FIRST_STEP + STEPS.length;

    private static final int WHOLE = 1000;
    private static final int COLUMNS = 9;

    @Nullable
    private final EssentiaEngineBlockEntity engine;
    private final int inside;
    private final DataSlot progress = DataSlot.standalone();
    private final DataSlot kept = DataSlot.standalone();

    public EngineMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(Thaumation.ENGINE_MENU.get(), containerId);
        engine = inventory.player.level().getBlockEntity(pos) instanceof EssentiaEngineBlockEntity found ? found : null;
        addDataSlot(progress);
        addDataSlot(kept);
        if (engine != null) {
            for (int i = 0; i < EssentiaEngineBlockEntity.CELLS; i++) {
                int cell = i;
                addSlot(new Slot(engine.cells, i, CELLS_X + i % 3 * CELL, GRID_Y + i / 3 * CELL) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return engine.fits(cell, stack);
                    }
                });
            }
            for (int i = 0; i < EssentiaEngineBlockEntity.CRYSTALS; i++) {
                addSlot(new Slot(engine.crystals, i, PATTERN_X + i * CELL, CRYSTALS_Y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return engine.crystalCost(stack) > 0;
                    }
                });
            }
            for (int i = 0; i < EssentiaEngineBlockEntity.CELLS; i++) {
                addSlot(new Slot(engine.results, i, RESULTS_X + i % 3 * CELL, GRID_Y + i / 3 * CELL) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }
        inside = slots.size();
        for (int i = 0; i < 4 * COLUMNS; i++) {
            boolean hotbar = i < COLUMNS;
            addSlot(new Slot(inventory, i, PATTERN_X + i % COLUMNS * CELL, INVENTORY_Y + (hotbar ? 58 : (i / COLUMNS - 1) * CELL)));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (engine == null || player.level().isClientSide || button < 0 || button > ROUSE) {
            return false;
        }
        if (button < FIRST_STEP) {
            engine.show(button, getCarried(), player);
        } else if (button == ROUSE) {
            engine.rouse();
        } else {
            engine.keep(engine.kept() + STEPS[button - FIRST_STEP]);
        }
        return true;
    }

    void cut(ResourceLocation recipe) {
        if (engine != null) {
            engine.cut(recipe);
        }
    }

    /** The first stone that was fed in, or else what the cursor holds: what the shapes on offer are cut from. */
    public ItemStack uncut() {
        for (int i = 0; i < EssentiaEngineBlockEntity.CELLS; i++) {
            if (getSlot(i).hasItem()) {
                return getSlot(i).getItem();
            }
        }
        return getCarried();
    }

    @Override
    public void broadcastChanges() {
        if (engine != null) {
            progress.set(Math.min(WHOLE, engine.progress() * WHOLE / Config.ENGINE_TICKS.get()));
            kept.set(engine.kept());
        }
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (engine == null || player.level().isClientSide || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index >= inside) {
            slot.setByPlayer(engine.insertByHand(slot.getItem()));
        } else {
            ItemStack moving = slot.getItem().copy();
            moveItemStackTo(moving, inside, slots.size(), true);
            slot.setByPlayer(moving);
        }
        return ItemStack.EMPTY;
    }

    /** From 0 to 1, how far the work in hand has come. */
    public float progress() {
        return progress.get() / (float) WHOLE;
    }

    public int kept() {
        return kept.get();
    }

    @Nullable
    public EssentiaEngineBlockEntity engine() {
        return engine;
    }

    @Override
    public boolean stillValid(Player player) {
        return engine != null && Container.stillValidBlockEntity(engine, player);
    }
}
