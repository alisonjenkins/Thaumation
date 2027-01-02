package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import dan200.computercraft.api.detail.BlockReference;
import dan200.computercraft.api.detail.VanillaDetailRegistries;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** What a golem does with its hands when its program says so. What it breaks goes into them, and onto the ground when they are full. */
final class GolemWork {
    private static final Supplier<GolemTrait> BREAKER = Stance.trait("breaker");
    /** What breaker arms are as good as, the first that suits a block. */
    private static final List<Item> ARMS = List.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_AXE);
    /** As long as a turtle takes. */
    private static final int WORK_TICKS = 8;

    private final IGolemAPI golem;
    private final Mob body;
    private final Stance stance;
    private Deputy deputy;
    private int selected;
    private int pause;

    GolemWork(IGolemAPI golem, Mob body, Stance stance) {
        this.golem = golem;
        this.body = body;
        this.stance = stance;
    }

    /** How long the last piece of work keeps the golem busy. Asking forgets it. */
    int pause() {
        int ticks = pause;
        pause = 0;
        return ticks;
    }

    int selected() {
        return selected;
    }

    boolean select(int slot) {
        if (slot >= golem.hands().contents().size()) {
            return false;
        }
        selected = slot;
        return true;
    }

    /** Nothing, for a hand that the golem does not have. */
    ItemStack held(int slot) {
        List<ItemStack> hands = golem.hands().contents();
        return slot < hands.size() ? hands.get(slot) : ItemStack.EMPTY;
    }

    Object[] detect(Way way) {
        BlockState state = body.level().getBlockState(target(way));
        return new Object[] {!state.isAir() && !state.liquid()};
    }

    Object[] inspect(Way way) {
        BlockReference block = new BlockReference(body.level(), target(way));
        return block.state().isAir() ? LunarMind.no("No block to inspect")
                : new Object[] {true, VanillaDetailRegistries.BLOCK_IN_WORLD.getDetails(block)};
    }

    private BlockPos target(Way way) {
        return stance.cell().relative(way.from(stance.facing()));
    }

    Object[] dig(Way way) {
        if (!golem.properties().hasTrait(BREAKER.get())) {
            return LunarMind.no("These arms cannot break blocks");
        }
        BlockPos pos = target(way);
        BlockState state = body.level().getBlockState(pos);
        if (state.isAir() || state.liquid()) {
            return LunarMind.no("There is nothing to dig here");
        }
        if (state.getDestroySpeed(body.level(), pos) < 0) {
            return LunarMind.no("That cannot be broken");
        }
        Deputy deputy = deputy(way);
        if (!body.level().mayInteract(deputy, pos)) {
            return LunarMind.no("That place is protected");
        }
        deputy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ARMS.stream()
                .filter(tool -> new ItemStack(tool).isCorrectToolForDrops(state)).findFirst().orElse(ARMS.getFirst())));
        boolean broken;
        try {
            broken = deputy.gameMode.destroyBlock(pos);
        } finally {
            // The arms were only lent.
            deputy.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            empty(deputy);
        }
        if (!broken) {
            return LunarMind.no("That place is protected");
        }
        if (way == Way.DOWN) {
            stance.teeter();
        }
        worked();
        return LunarMind.YES;
    }

    Object[] place(Way way) {
        ItemStack hand = held(selected);
        if (hand.isEmpty()) {
            return LunarMind.no("There is nothing in this hand to place");
        }
        if (!(hand.getItem() instanceof BlockItem)) {
            return LunarMind.no("That is not a block");
        }
        BlockPos pos = target(way);
        if (!body.level().getBlockState(pos).canBeReplaced()) {
            return LunarMind.no("There is something here already");
        }
        Deputy deputy = deputy(way);
        if (!body.level().mayInteract(deputy, pos)) {
            return LunarMind.no("That place is protected");
        }
        // Out of the golem's hand before it is used, so that it is never in two places.
        ItemStack one = hand.split(1);
        ItemStack before = one.copy();
        deputy.setItemInHand(InteractionHand.MAIN_HAND, one);
        // A crouching player places blocks instead of opening what is there.
        deputy.setShiftKeyDown(true);
        boolean placed;
        try {
            Direction side = way.from(stance.facing()).getOpposite();
            placed = deputy.gameMode.useItemOn(deputy, body.level(), one, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false)).consumesAction();
        } finally {
            ItemStack left = deputy.getMainHandItem();
            if (!left.isEmpty() && ItemStack.isSameItemSameComponents(left, before) && !body.isRemoved() && held(selected) == hand) {
                hand.grow(left.getCount());
                deputy.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            empty(deputy);
        }
        if (!placed) {
            return LunarMind.no("It cannot be placed here");
        }
        worked();
        return LunarMind.YES;
    }

    private void worked() {
        pause = WORK_TICKS;
        golem.animateSwing();
    }

    private Deputy deputy(Way way) {
        ServerLevel level = (ServerLevel) body.level();
        UUID owner = golem.ownerIdentity().orElse(null);
        if (deputy == null || deputy.level() != level || owner != null && !deputy.getUUID().equals(owner)) {
            deputy = Deputy.of(level, owner, this);
        }
        deputy.stand(body, way.from(stance.facing()), stance.facing());
        return deputy;
    }

    private void empty(Deputy deputy) {
        Inventory pockets = deputy.getInventory();
        for (int slot = 0; slot < pockets.getContainerSize(); slot++) {
            ItemStack left = take(pockets.removeItemNoUpdate(slot));
            if (!left.isEmpty()) {
                body.spawnAtLocation(left);
            }
        }
    }

    /** Returns what did not fit. */
    private ItemStack take(ItemStack stack) {
        return stack.isEmpty() || body.isRemoved() || !body.isAlive() ? stack : golem.hands().hold(stack);
    }

    /** What the block drops is not in the world yet, so what fits never lies on the ground. */
    static void dropped(BlockDropsEvent event) {
        if (event.getBreaker() instanceof Deputy deputy) {
            event.getDrops().removeIf(drop -> {
                ItemStack left = deputy.work.take(drop.getItem().copy());
                drop.setItem(left);
                return left.isEmpty();
            });
        }
    }
}
