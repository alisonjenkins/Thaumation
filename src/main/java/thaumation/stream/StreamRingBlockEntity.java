package thaumation.stream;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import thaumation.Thaumation;

public final class StreamRingBlockEntity extends StreamNodeBlockEntity {
    public StreamRingBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.STREAM_RING_ENTITY.get(), pos, state);
    }

    @Override
    public boolean isEnd() {
        return false;
    }
}
