package thaumation.stream;

import com.leclowndu93150.thaumaturge.api.casters.IInteractWithCaster;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

abstract class StreamNodeBlock extends BaseEntityBlock implements IInteractWithCaster {
    StreamNodeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onCasterRightClick(Level level, ItemStack caster, Player player, BlockPos pos, Direction side, InteractionHand hand) {
        if (player instanceof ServerPlayer toucher) {
            Wand.touch(toucher, pos);
        }
        return true;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof StreamNodeBlockEntity node) {
            node.removed();
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
