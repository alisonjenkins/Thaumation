package thaumation.oven;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import thaumation.block.OvenBlock;

/** For the book and for creative mode: places a whole Oven on the block that is clicked. */
public final class OvenItem extends BlockItem {
    public OvenItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos fire = context.getClickedPos().above();
        if (!OvenBlock.build(level, fire, context)) {
            return InteractionResult.FAIL;
        }
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
