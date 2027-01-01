package net.minecraft.world.level;

public interface BlockGetter extends net.minecraft.world.level.LevelHeightAccessor, net.neoforged.neoforge.common.extensions.IBlockGetterExtension {
    public abstract net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos a0);
}
