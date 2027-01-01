package thaumation.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.event.level.BlockEvent;
import javax.annotation.Nullable;

/** A block that players cannot break while a storm depends on it. */
public abstract class TetheredBlock extends BaseEntityBlock {
    protected TetheredBlock(Properties properties) {
        super(properties);
    }

    /** Why it cannot be broken now, or null if it can. A client may not know, and then says null. */
    @Nullable
    protected abstract Component refusal(BlockGetter level, BlockPos pos);

    /** Creative mode breaks blocks without asking {@link #getDestroyProgress}. */
    public static void breaking(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof TetheredBlock block) {
            Component why = block.refusal(event.getLevel(), event.getPos());
            if (why != null) {
                event.setCanceled(true);
                event.getPlayer().displayClientMessage(why, true);
            }
        }
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return refusal(level, pos) == null ? super.getDestroyProgress(state, player, level, pos) : 0;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        Component why = refusal(level, pos);
        if (why != null && !level.isClientSide) {
            player.displayClientMessage(why, true);
        }
    }

    /** A client that guessed wrong would throw away what it knows of the contents, so it waits to be told. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        return !level.isClientSide && super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    protected void spawnDestroyParticles(Level level, Player player, BlockPos pos, BlockState state) {
        if (refusal(level, pos) == null) {
            super.spawnDestroyParticles(level, player, pos, state);
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
