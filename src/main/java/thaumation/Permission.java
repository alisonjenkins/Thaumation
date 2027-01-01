package thaumation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.LockCode;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** What a player may open, as the land's owner, locks and other mods see it. */
public final class Permission {
    private Permission() {
    }

    /** Can show the player the notice that the land's owner has set, so do not ask over and over. */
    public static boolean mayOpen(ServerPlayer player, BlockPos pos) {
        return !player.isSpectator() && player.serverLevel().mayInteract(player, pos) && unlocked(player, pos) && clickAllowed(player, pos);
    }

    private static boolean unlocked(ServerPlayer player, BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof BaseContainerBlockEntity container)) {
            return true;
        }
        // canOpen alone would rattle the lock out loud.
        LockCode lock = container.collectComponents().getOrDefault(DataComponents.LOCK, LockCode.NO_LOCK);
        return lock.unlocksWith(player.getMainHandItem()) && container.canOpen(player);
    }

    /** Mods that protect land refuse the click itself, so this asks as a click with an empty hand would. */
    private static boolean clickAllowed(ServerPlayer player, BlockPos pos) {
        InteractionHand hand = player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        boolean sneaking = player.isShiftKeyDown();
        player.setShiftKeyDown(false);
        try {
            PlayerInteractEvent.RightClickBlock click = new PlayerInteractEvent.RightClickBlock(player, hand, pos,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            NeoForge.EVENT_BUS.post(click);
            return !click.isCanceled() && click.getUseBlock() != TriState.FALSE;
        } finally {
            player.setShiftKeyDown(sneaking);
        }
    }
}
