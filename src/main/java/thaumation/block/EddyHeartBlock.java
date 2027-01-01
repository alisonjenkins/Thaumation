package thaumation.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;

public final class EddyHeartBlock extends TetheredBlock {
    private static final Component TITLE = Component.translatable("screen.thaumation.eddy_heart");
    private static final MapCodec<EddyHeartBlock> CODEC = simpleCodec(EddyHeartBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);

    public EddyHeartBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<EddyHeartBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EddyHeartBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Thaumation.EDDY_HEART_ENTITY.get(), EddyHeartBlockEntity::serverTick);
    }

    @Override
    @Nullable
    protected Component refusal(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm && storm.holdsAnything()
                ? Component.translatable("message.thaumation.eddy.not_empty") : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            ItemStack rest = storm.insert(stack);
            player.setItemInHand(hand, rest);
            if (!rest.isEmpty()) {
                player.displayClientMessage(storm.whyFull(rest), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(getMenuProvider(state, level, pos), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider((id, inventory, player) -> new EddyMenu(id, inventory, pos), TITLE);
    }

    /** Covers every way a block can go, including explosions, pistons of other mods and commands. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!moving && !state.is(newState.getBlock()) && level instanceof ServerLevel
                && level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm && !storm.contents().isEmpty()) {
            ItemStack item = new ItemStack(this);
            item.set(Thaumation.PACKED.get(), storm.pack());
            ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, item);
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Only an empty storm drops here; a full one drops in {@link #onRemove}. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof EddyHeartBlockEntity storm
                && (storm.packed() || !storm.contents().isEmpty())
                ? List.of() : List.of(new ItemStack(this));
    }
}
