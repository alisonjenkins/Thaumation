package net.minecraft.world.level.block.state;

public abstract class BlockBehaviour implements net.minecraft.world.flag.FeatureElement {
    protected abstract com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.Block> codec();
    protected float getDestroyProgress(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.entity.player.Player a1, net.minecraft.world.level.BlockGetter a2, net.minecraft.core.BlockPos a3) { throw new AssertionError(); }
    protected java.util.List<net.minecraft.world.item.ItemStack> getDrops(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.storage.loot.LootParams.Builder a1) { throw new AssertionError(); }
    protected net.minecraft.world.InteractionResult useWithoutItem(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.Level a1, net.minecraft.core.BlockPos a2, net.minecraft.world.entity.player.Player a3, net.minecraft.world.phys.BlockHitResult a4) { throw new AssertionError(); }
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack a0, net.minecraft.world.level.block.state.BlockState a1, net.minecraft.world.level.Level a2, net.minecraft.core.BlockPos a3, net.minecraft.world.entity.player.Player a4, net.minecraft.world.InteractionHand a5, net.minecraft.world.phys.BlockHitResult a6) { throw new AssertionError(); }
    protected net.minecraft.world.level.block.RenderShape getRenderShape(net.minecraft.world.level.block.state.BlockState a0) { throw new AssertionError(); }
    protected net.minecraft.world.level.block.state.BlockState mirror(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.block.Mirror a1) { throw new AssertionError(); }
    protected net.minecraft.world.level.block.state.BlockState rotate(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.block.Rotation a1) { throw new AssertionError(); }
    protected net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.BlockGetter a1, net.minecraft.core.BlockPos a2, net.minecraft.world.phys.shapes.CollisionContext a3) { throw new AssertionError(); }
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.BlockGetter a1, net.minecraft.core.BlockPos a2, net.minecraft.world.phys.shapes.CollisionContext a3) { throw new AssertionError(); }
    protected void attack(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.Level a1, net.minecraft.core.BlockPos a2, net.minecraft.world.entity.player.Player a3) { throw new AssertionError(); }
    protected void entityInside(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.Level a1, net.minecraft.core.BlockPos a2, net.minecraft.world.entity.Entity a3) { throw new AssertionError(); }
    protected void onPlace(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.Level a1, net.minecraft.core.BlockPos a2, net.minecraft.world.level.block.state.BlockState a3, boolean a4) { throw new AssertionError(); }
    protected void onRemove(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.Level a1, net.minecraft.core.BlockPos a2, net.minecraft.world.level.block.state.BlockState a3, boolean a4) { throw new AssertionError(); }
    protected void randomTick(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.server.level.ServerLevel a1, net.minecraft.core.BlockPos a2, net.minecraft.util.RandomSource a3) { throw new AssertionError(); }
    public static <B extends net.minecraft.world.level.block.Block> com.mojang.serialization.MapCodec<B> simpleCodec(java.util.function.Function<net.minecraft.world.level.block.state.BlockBehaviour.Properties, B> a0) { throw new AssertionError(); }
    public abstract static class BlockStateBase extends net.minecraft.world.level.block.state.StateHolder<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.state.BlockState> {
        public boolean canBeReplaced() { throw new AssertionError(); }
        public boolean canBeReplaced(net.minecraft.world.item.context.BlockPlaceContext a0) { throw new AssertionError(); }
        public boolean is(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> a0) { throw new AssertionError(); }
        public boolean is(net.minecraft.world.level.block.Block a0) { throw new AssertionError(); }
        public boolean isAir() { throw new AssertionError(); }
        public boolean isCollisionShapeFullBlock(net.minecraft.world.level.BlockGetter a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
        public boolean isSolidRender(net.minecraft.world.level.BlockGetter a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
        public boolean liquid() { throw new AssertionError(); }
        public float getDestroySpeed(net.minecraft.world.level.BlockGetter a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
        public java.util.List<net.minecraft.world.item.ItemStack> getDrops(net.minecraft.world.level.storage.loot.LootParams.Builder a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.Block getBlock() { throw new AssertionError(); }
        public net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(net.minecraft.world.level.BlockGetter a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
    }
    public static class Properties {
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties isRedstoneConductor(net.minecraft.world.level.block.state.BlockBehaviour.StatePredicate a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties lightLevel(java.util.function.ToIntFunction<net.minecraft.world.level.block.state.BlockState> a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties mapColor(net.minecraft.world.level.material.MapColor a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties noCollission() { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties noOcclusion() { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties pushReaction(net.minecraft.world.level.material.PushReaction a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties randomTicks() { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties requiresCorrectToolForDrops() { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties sound(net.minecraft.world.level.block.SoundType a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties strength(float a0) { throw new AssertionError(); }
        public net.minecraft.world.level.block.state.BlockBehaviour.Properties strength(float a0, float a1) { throw new AssertionError(); }
        public static net.minecraft.world.level.block.state.BlockBehaviour.Properties of() { throw new AssertionError(); }
    }
    public interface StatePredicate {
        public abstract boolean test(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.BlockGetter a1, net.minecraft.core.BlockPos a2);
    }
}
