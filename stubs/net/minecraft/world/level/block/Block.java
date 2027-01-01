package net.minecraft.world.level.block;

public class Block extends net.minecraft.world.level.block.state.BlockBehaviour implements net.minecraft.world.level.ItemLike, net.neoforged.neoforge.common.extensions.IBlockExtension {
    protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.Block> codec() { throw new AssertionError(); }
    protected void spawnDestroyParticles(net.minecraft.world.level.Level a0, net.minecraft.world.entity.player.Player a1, net.minecraft.core.BlockPos a2, net.minecraft.world.level.block.state.BlockState a3) { throw new AssertionError(); }
    public Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties a0) { }
    public static net.minecraft.world.phys.shapes.VoxelShape box(double a0, double a1, double a2, double a3, double a4, double a5) { throw new AssertionError(); }
    public void appendHoverText(net.minecraft.world.item.ItemStack a0, net.minecraft.world.item.Item.TooltipContext a1, java.util.List<net.minecraft.network.chat.Component> a2, net.minecraft.world.item.TooltipFlag a3) { throw new AssertionError(); }
}
