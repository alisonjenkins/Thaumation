package thaumation.block;

import com.mojang.serialization.MapCodec;

/** A Mooring that does more for a Gyre, and nothing for an Eddy. */
public final class RunedMooringBlock extends BrassMooringBlock {
    private static final MapCodec<BrassMooringBlock> CODEC = simpleCodec(RunedMooringBlock::new);

    public RunedMooringBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<BrassMooringBlock> codec() {
        return CODEC;
    }

    @Override
    boolean runed() {
        return true;
    }
}
