package thaumation.stream;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import thaumation.block.NameTag;

public final class SpoutBlock extends StreamNodeBlock {
    /** Where the thing stands that the Spout serves: beside it, or below it. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;
    private static final MapCodec<SpoutBlock> CODEC = simpleCodec(SpoutBlock::new);
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 16, 13);

    public SpoutBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpoutBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Turns to the block that was clicked, or else to any neighbour that can hold things. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        List<Direction> sides = new ArrayList<>();
        sides.add(context.getClickedFace().getOpposite());
        sides.add(context.getHorizontalDirection());
        Direction.Plane.HORIZONTAL.forEach(sides::add);
        sides.add(Direction.DOWN);
        sides.removeIf(side -> side == Direction.UP);
        for (Direction side : sides) {
            if (context.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, context.getClickedPos().relative(side), side.getOpposite()) != null) {
                return defaultBlockState().setValue(FACING, side);
            }
        }
        return defaultBlockState().setValue(FACING, sides.getFirst());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (NameTag.names(stack) && level.getBlockEntity(pos) instanceof SpoutBlockEntity spout) {
            if (!level.isClientSide) {
                spout.name(player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(stack.getItem() instanceof SigilItem item) || !(level.getBlockEntity(pos) instanceof SpoutBlockEntity spout)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer toucher && spout.sigil() != item.sigil()) {
            giveSigil(toucher, spout);
            spout.setSigil(toucher, item.sigil());
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer toucher && level.getBlockEntity(pos) instanceof SpoutBlockEntity spout) {
            if (player.isShiftKeyDown()) {
                giveSigil(toucher, spout);
                spout.setSigil(toucher, null);
            } else if (spout.sigil() == null) {
                toucher.displayClientMessage(Wait.NO_SIGIL.message(), true);
            } else {
                toucher.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new SpoutMenu(id, inventory, pos),
                        spout.name() == null ? getName() : spout.name()), pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void giveSigil(ServerPlayer player, SpoutBlockEntity spout) {
        if (spout.sigil() != null) {
            player.getInventory().placeItemBackInInventory(new ItemStack(SigilItem.of(spout.sigil())));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof SpoutBlockEntity spout) {
            if (spout.sigil() != null) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(SigilItem.of(spout.sigil())));
            }
            spout.dropName();
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
