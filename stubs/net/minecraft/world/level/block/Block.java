package net.minecraft.world.level.block;

public class Block extends net.minecraft.world.level.block.state.BlockBehaviour implements net.minecraft.world.level.ItemLike, net.neoforged.neoforge.common.extensions.IBlockExtension {
    protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.Block> codec() { throw new AssertionError(); }
    protected final void registerDefaultState(net.minecraft.world.level.block.state.BlockState a0) { throw new AssertionError(); }
    protected net.minecraft.world.level.block.state.StateDefinition<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.state.BlockState> stateDefinition;
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.state.BlockState> a0) { throw new AssertionError(); }
    protected void spawnDestroyParticles(net.minecraft.world.level.Level a0, net.minecraft.world.entity.player.Player a1, net.minecraft.core.BlockPos a2, net.minecraft.world.level.block.state.BlockState a3) { throw new AssertionError(); }
    public Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties a0) { }
    public final net.minecraft.world.level.block.state.BlockState defaultBlockState() { throw new AssertionError(); }
    public final net.minecraft.world.level.block.state.BlockState withPropertiesOf(net.minecraft.world.level.block.state.BlockState a0) { throw new AssertionError(); }
    public java.lang.String getDescriptionId() { throw new AssertionError(); }
    public net.minecraft.network.chat.MutableComponent getName() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader a0, net.minecraft.core.BlockPos a1, net.minecraft.world.level.block.state.BlockState a2) { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext a0) { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.StateDefinition<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.state.BlockState> getStateDefinition() { throw new AssertionError(); }
    public static final int UPDATE_ALL = (int) 3;
    public static final int UPDATE_CLIENTS = (int) 2;
    public static final int UPDATE_SUPPRESS_DROPS = (int) 32;
    public static net.minecraft.world.level.block.state.BlockState updateFromNeighbourShapes(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.LevelAccessor a1, net.minecraft.core.BlockPos a2) { throw new AssertionError(); }
    public static net.minecraft.world.phys.shapes.VoxelShape box(double a0, double a1, double a2, double a3, double a4, double a5) { throw new AssertionError(); }
    public static void updateOrDestroy(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.block.state.BlockState a1, net.minecraft.world.level.LevelAccessor a2, net.minecraft.core.BlockPos a3, int a4) { throw new AssertionError(); }
    public void appendHoverText(net.minecraft.world.item.ItemStack a0, net.minecraft.world.item.Item.TooltipContext a1, java.util.List<net.minecraft.network.chat.Component> a2, net.minecraft.world.item.TooltipFlag a3) { throw new AssertionError(); }
    public void setPlacedBy(net.minecraft.world.level.Level a0, net.minecraft.core.BlockPos a1, net.minecraft.world.level.block.state.BlockState a2, net.minecraft.world.entity.LivingEntity a3, net.minecraft.world.item.ItemStack a4) { throw new AssertionError(); }
}
