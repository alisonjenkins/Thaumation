package net.minecraft.world.level;

public interface BlockGetter extends net.minecraft.world.level.LevelHeightAccessor, net.neoforged.neoforge.common.extensions.IBlockGetterExtension {
    public abstract net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos a0);
    public abstract net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos a0);
    public static <T, C> T traverseBlocks(net.minecraft.world.phys.Vec3 a0, net.minecraft.world.phys.Vec3 a1, C a2, java.util.function.BiFunction<C, net.minecraft.core.BlockPos, T> a3, java.util.function.Function<C, T> a4) { throw new AssertionError(); }
}
