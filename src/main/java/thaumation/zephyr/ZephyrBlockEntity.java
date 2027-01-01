package thaumation.zephyr;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import thaumation.Thaumation;

/** Keeps nothing: it is there for the moving air to be drawn. */
public final class ZephyrBlockEntity extends BlockEntity {
    public ZephyrBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.ZEPHYR_ENTITY.get(), pos, state);
    }
}
