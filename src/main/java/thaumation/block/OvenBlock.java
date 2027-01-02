package thaumation.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import thaumation.Thaumation;
import thaumation.oven.Cell;
import thaumation.oven.OvenBlockEntity;
import thaumation.oven.Was;

/** The fire in the middle of an Oven. It holds everything; the 26 blocks around it are {@link OvenPartBlock}s. */
public final class OvenBlock extends BaseEntityBlock {
    /** Away from the mouth, as Thaumaturge's blueprints turn such a block. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final MapCodec<OvenBlock> CODEC = simpleCodec(OvenBlock::new);

    public OvenBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public static Direction front(BlockState state) {
        return state.getValue(FACING).getOpposite();
    }

    /** Puts a whole Oven there, its mouth towards the one who places it. */
    public static boolean build(Level level, BlockPos fire, BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        Player player = context.getPlayer();
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            BlockPos pos = Cell.from(fire, cell);
            if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context) || player != null && !level.mayInteract(player, pos)
                    || !level.isUnobstructed(Blocks.BRICKS.defaultBlockState(), pos, CollisionContext.empty())) {
                return false;
            }
        }
        if (!level.isClientSide) {
            level.setBlock(fire, Thaumation.OVEN.get().defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
            for (int cell = 0; cell < Cell.COUNT; cell++) {
                if (cell != Cell.FIRE) {
                    BlockState part = Thaumation.OVEN_PART.get().defaultBlockState()
                            .setValue(OvenPartBlock.WAS, Was.at(cell, facing.getOpposite())).setValue(OvenPartBlock.CELL, cell);
                    level.setBlock(Cell.from(fire, cell), part, Block.UPDATE_ALL);
                }
            }
        }
        return true;
    }

    @Override
    protected MapCodec<OvenBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OvenBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Thaumation.OVEN_ENTITY.get(), level.isClientSide ? OvenBlockEntity::clientTick : OvenBlockEntity::serverTick);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (before.is(Blocks.CAMPFIRE) && level.getBlockEntity(pos) instanceof OvenBlockEntity oven) {
            oven.remember(before);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        OvenBlockEntity oven = !state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof OvenBlockEntity there ? there : null;
        super.onRemove(state, level, pos, newState, moving);
        if (oven != null) {
            oven.letGo();
            OvenBlockEntity.turnBack(level, pos);
        }
    }

    /** It was whole when it became a part of this, and a broken campfire is only charcoal. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(Blocks.CAMPFIRE));
    }

    /** Its renderer draws it. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }
}
