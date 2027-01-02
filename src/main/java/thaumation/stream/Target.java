package thaumation.stream;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Thaumation;
import thaumation.block.EssentiaEngineBlock;
import thaumation.block.OvenPartBlock;
import thaumation.zephyr.Chest;

/**
 * What a Spout serves.
 *
 * @param pos       the same place whichever part of it the Spout stands at
 * @param otherHalf of a large chest
 */
record Target(BlockPos pos, @Nullable BlockPos otherHalf, BlockState state, IItemHandler items, @Nullable Maker maker) {
    /** Destroys what it cannot smelt. */
    private static final TagKey<Block> SMELTS_ONLY = tag("spout_smelts_only");
    private static final TagKey<Block> IGNORED = tag("spout_ignores");

    /** Null too if its loot is still to be made or a part of it is not loaded. */
    @Nullable
    static Target find(Level level, BlockPos spout, Direction facing) {
        BlockPos beside = spout.relative(facing);
        Chest chest = Chest.at(level, beside, state -> !state.isAir() && !state.is(IGNORED));
        IItemHandler items = chest == null ? null : level.getCapability(Capabilities.ItemHandler.BLOCK, beside, facing.getOpposite());
        if (items == null) {
            return null;
        }
        BlockState state = level.getBlockState(beside);
        Maker maker = maker(level, beside, state, facing.getOpposite());
        return new Target(maker == null ? chest.pos() : maker.getBlockPos(), chest.otherHalf(), state, items, maker);
    }

    /** What makes things of its own accord behind this side of a block. */
    @Nullable
    static Maker maker(Level level, BlockPos pos, BlockState state, Direction side) {
        return state.getBlock() instanceof EssentiaEngineBlock ? EssentiaEngineBlock.engine(level, pos, state)
                : state.getBlock() instanceof OvenPartBlock ? OvenPartBlock.below(level, pos, state, side) : null;
    }

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Thaumation.ID, name));
    }

    /** A maker at work makes its own room, so nobody has to come when it is full. */
    Wait full() {
        return maker != null && maker.working() ? Wait.NOTHING : Wait.FULL;
    }

    boolean smeltsOnly() {
        return state.is(SMELTS_ONLY);
    }
}
