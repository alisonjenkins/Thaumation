package thaumation.block;

import com.leclowndu93150.thaumaturge.api.casters.IInteractWithCaster;
import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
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
import thaumation.calling.Calling;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;
import thaumation.storage.StormState;
import thaumation.stream.Wand;

public final class EddyHeartBlock extends TetheredBlock implements IInteractWithCaster {
    private static final Component TITLE = Component.translatable("screen.thaumation.eddy_heart");
    private static final Component GYRE_TITLE = Component.translatable("screen.thaumation.gyre");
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
        return createTickerHelper(type, Thaumation.EDDY_HEART_ENTITY.get(),
                level.isClientSide ? (l, p, s, storm) -> storm.flow().tick() : EddyHeartBlockEntity::serverTick);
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
            if (Seed.plant(player, stack, storm)) {
                player.displayClientMessage(Component.translatable("message.thaumation.gyre.folded"), true);
                return ItemInteractionResult.SUCCESS;
            }
            if (storm.state().phase() == StormState.Phase.WAITING) {
                storm.become(storm.state().as(StormState.Phase.AWAKE));
            }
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
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm) {
            if (storm.awake()) {
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new EddyMenu(id, inventory, pos),
                        storm.state().gyre() ? GYRE_TITLE : TITLE), pos);
            } else {
                boolean gaveBack = player.isSecondaryUseActive() && Seed.giveBack(player, storm);
                player.displayClientMessage(gaveBack ? Component.translatable("message.thaumation.gyre.unfolded") : storm.quiet(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean onCasterRightClick(Level level, ItemStack caster, Player player, BlockPos pos, Direction side, InteractionHand hand) {
        if (player instanceof ServerPlayer toucher) {
            if (level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm && !storm.awake()) {
                Calling.touchHeart(toucher, storm);
            } else {
                Wand.touch(toucher, pos);
            }
        }
        return true;
    }

    /** Nothing but {@code eddy_sleeps} makes a new storm sleep, and never one that was awake before. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && Config.EDDY_SLEEPS.get() && !stack.has(Thaumation.PACKED.get()) && !stack.has(Thaumation.STORM.get())
                && level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm) {
            storm.become(StormState.DEFAULT.as(StormState.Phase.ASLEEP));
        }
    }

    /** An awake Eddy says so only where it would otherwise fall asleep, as it must stack with new ones elsewhere. */
    private ItemStack itemOf(EddyHeartBlockEntity storm) {
        ItemStack item = new ItemStack(this);
        if (!storm.state().equals(StormState.DEFAULT) || Config.EDDY_SLEEPS.get()) {
            item.set(Thaumation.STORM.get(), storm.state());
        }
        return item;
    }

    /** Covers every way a block can go, including explosions, pistons of other mods and commands. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!moving && !state.is(newState.getBlock()) && level instanceof ServerLevel
                && level.getBlockEntity(pos) instanceof EddyHeartBlockEntity storm) {
            if (storm.calling() != null) {
                storm.calling().fail();
            }
            storm.streams().letGo((ServerLevel) level);
            if (storm.holdsAnything()) {
                ItemStack item = itemOf(storm);
                item.set(Thaumation.PACKED.get(), storm.pack());
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, item);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Only an empty storm drops here; a full one drops in {@link #onRemove}. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof EddyHeartBlockEntity storm
                ? storm.packed() || storm.holdsAnything() ? List.of() : List.of(itemOf(storm)) : List.of(new ItemStack(this));
    }
}
