package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.IGolemProperties;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemComponent;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;

/** A golem's owner touches it with a Lunar Mind, which takes the place of its head. */
final class Giving {
    private Giving() {
    }

    /** Last, so that whatever protects golems can refuse first. */
    static void touch(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        Entity body = event.getTarget();
        ItemStack mind = event.getItemStack();
        if (!mind.is(DeskMind.ITEM) || player.isShiftKeyDown() || player.isSpectator() || !body.isAlive()
                || !(body instanceof IGolemAPI golem) || LunarHead.isWornBy(golem)
                || !golem.ownerIdentity().filter(player.getUUID()::equals).isPresent()) {
            return;
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        event.setCanceled(true);
        if (!event.getLevel().isClientSide()) {
            give(golem, body, mind);
        }
    }

    /**
     * The mind is used up even in creative mode, or it would be one number in two places. A Golem Press takes everything
     * a head is made of, and a golem with another head no longer leaves it behind, so the old one comes off whole.
     */
    private static void give(IGolemAPI golem, Entity body, ItemStack mind) {
        IGolemProperties before = golem.properties();
        List<ItemStack> old = before.head().components().stream()
                .map((GolemComponent part) -> part.resolve(before.material())).toList();
        LunarMemory memory = DeskMind.memory(mind, body.registryAccess());
        mind.shrink(1);
        body.setData(LunarHead.MEMORY.get(), memory);
        golem.applyBuild(before.withHead(LunarHead.HEAD.get()));
        old.forEach(body::spawnAtLocation);
        body.playSound(SoundEvents.COPPER_PLACE, 1, 1);
    }
}
