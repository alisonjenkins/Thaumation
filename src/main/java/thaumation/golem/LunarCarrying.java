package thaumation.golem;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Takes a golem's memory along when its owner picks it up and puts it down. Thaumaturge makes the item, and later the
 * golem, while it handles the click, so a click is remembered until what it makes joins the level.
 */
final class LunarCarrying {
    private static final ResourceLocation GOLEM_ITEM = ResourceLocation.fromNamespaceAndPath("thaumaturge", "golem");
    private static final double SAME_SPOT = 1.0E-4;
    /** How far from the player a golem can be put down, with room for what lengthens arms. */
    private static final double REACH = 4;

    private static Entity lifted;
    private static Player placer;
    private static LunarMemory placed;

    private LunarCarrying() {
    }

    /** Last, so as not to hear of clicks that were cancelled. */
    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LunarCarrying::lift);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LunarCarrying::place);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LunarCarrying::join);
        NeoForge.EVENT_BUS.addListener(LunarCarrying::leave);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> forget());
    }

    private static void forget() {
        lifted = null;
        placer = null;
        placed = null;
    }

    private static void lift(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        forget();
        if (event.getEntity().isShiftKeyDown() && isOwnedBy(event.getTarget(), event.getEntity())
                && !LunarHead.memory(event.getTarget()).isNone()) {
            lifted = event.getTarget();
        }
    }

    private static void place(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        forget();
        LunarMemory memory = event.getItemStack().get(LunarHead.CARRIED.get());
        if (memory != null && isGolem(event.getItemStack())) {
            placer = event.getEntity();
            placed = memory;
        }
    }

    private static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) {
            return;
        }
        Entity entity = event.getEntity();
        if (lifted != null && entity instanceof ItemEntity item && isGolem(item.getItem()) && lifted.level() == event.getLevel()
                && Math.abs(item.getX() - lifted.getX()) < SAME_SPOT && Math.abs(item.getZ() - lifted.getZ()) < SAME_SPOT) {
            ItemStack stack = item.getItem().copy();
            stack.set(LunarHead.CARRIED.get(), LunarHead.memory(lifted).awake());
            item.setItem(stack);
            forget();
        } else if (placed != null && placer.level() == event.getLevel() && isOwnedBy(entity, placer)
                && placer.canInteractWithEntity(entity.getBoundingBox(), REACH)) {
            if (LunarHolders.of(entity.getServer()).take(placed.number(), entity.getUUID())) {
                entity.setData(LunarHead.MEMORY.get(), placed);
            }
            forget();
        }
    }

    /** Also without ComputerCraft, or a golem picked up then would leave its number taken for good. */
    private static void leave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel().isClientSide() || !(entity instanceof IGolemAPI) || entity.getRemovalReason() == null
                || !entity.getRemovalReason().shouldDestroy() || LunarHead.memory(entity).isNone()) {
            return;
        }
        LunarHolders.of(entity.getServer()).letGo(LunarHead.memory(entity).number(), entity.getUUID());
    }

    private static boolean isOwnedBy(Entity entity, Player player) {
        return entity instanceof IGolemAPI golem && LunarHead.isWornBy(golem)
                && golem.ownerIdentity().filter(player.getUUID()::equals).isPresent();
    }

    private static boolean isGolem(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(GOLEM_ITEM);
    }
}
