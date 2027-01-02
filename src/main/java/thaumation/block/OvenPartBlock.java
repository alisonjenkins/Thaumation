package thaumation.block;

import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import thaumation.Thaumation;
import thaumation.oven.Cell;
import thaumation.oven.OvenBlockEntity;
import thaumation.oven.Was;

/** Everything of an Oven but its fire, which it passes all clicks on to. */
public final class OvenPartBlock extends Block implements IGogglesReadout {
    public static final EnumProperty<Was> WAS = EnumProperty.create("was", Was.class);
    /** Salis Mundus cannot tell a part where it stands, so until the fire has told it, this is {@link Cell#FIRE}. */
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, Cell.COUNT - 1);

    private static final MapCodec<OvenPartBlock> CODEC = simpleCodec(OvenPartBlock::new);
    private static final VoxelShape[] SHAPES = new VoxelShape[Cell.COUNT];

    /** Set by the client, the only one that knows which Oven is looked at. */
    public static IGogglesReadout sight = List::of;

    static {
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            SHAPES[cell] = shape(cell);
        }
    }

    public OvenPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WAS, Was.BRICKS).setValue(CELL, Cell.FIRE));
    }

    /** Roughly the plinth, the dome and the chimney. */
    private static VoxelShape shape(int cell) {
        if (cell == Cell.FIRE) {
            return Shapes.block();
        }
        if (cell == Cell.CHIMNEY) {
            return Shapes.or(Block.box(0, 0, 0, 16, 8, 16), Block.box(2.5, 8, 2.5, 13.5, 14, 13.5));
        }
        boolean corner = Cell.x(cell) != 0 && Cell.z(cell) != 0;
        return switch (Cell.y(cell)) {
            case -1 -> Block.box(0, 0, 0, 16, 15, 16);
            case 0 -> inwards(cell, corner ? 9 : 13, 16);
            default -> corner ? Shapes.empty() : inwards(cell, 6, 4);
        };
    }

    private static VoxelShape inwards(int cell, double width, double height) {
        int x = Cell.x(cell);
        int z = Cell.z(cell);
        return Block.box(x < 0 ? 16 - width : 0, 0, z < 0 ? 16 - width : 0, x > 0 ? width : 16, height, z > 0 ? width : 16);
    }

    /** The Oven that this is a part of, or null if it is gone, out of reach or still waking. */
    @Nullable
    public static OvenBlockEntity oven(Level level, BlockPos pos, BlockState state) {
        int cell = state.getValue(CELL);
        BlockPos fire = Cell.fire(pos, cell);
        return cell != Cell.FIRE && level.isLoaded(fire) && level.getBlockEntity(fire) instanceof OvenBlockEntity oven ? oven : null;
    }

    /** The Oven whose chimney opens on this side, or null. */
    @Nullable
    public static OvenBlockEntity below(Level level, BlockPos pos, BlockState state, @Nullable Direction side) {
        return state.getValue(CELL) == Cell.CHIMNEY && (side == null || side == Direction.UP) ? oven(level, pos, state) : null;
    }

    /** False too while it cannot be told. */
    private static boolean orphan(Level level, BlockPos pos, BlockState state) {
        int cell = state.getValue(CELL);
        if (cell != Cell.FIRE) {
            BlockPos fire = Cell.fire(pos, cell);
            return level.isLoaded(fire) && !level.getBlockState(fire).is(Thaumation.OVEN.get());
        }
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (!level.isLoaded(near) || level.getBlockState(near).is(Thaumation.OVEN.get())) {
                return false;
            }
        }
        return true;
    }

    private static boolean settleOrphan(Level level, BlockPos pos, BlockState state) {
        boolean orphan = !level.isClientSide && orphan(level, pos, state);
        if (orphan) {
            level.setBlock(pos, Block.updateFromNeighbourShapes(state.getValue(WAS).block.defaultBlockState(), level, pos), Block.UPDATE_ALL);
        }
        return orphan;
    }

    @Override
    protected MapCodec<OvenPartBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WAS, CELL);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        level.invalidateCapabilities(pos);
    }

    /** However one part goes, the Oven comes apart. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        super.onRemove(state, level, pos, newState, moving);
        if (!state.is(newState.getBlock())) {
            level.invalidateCapabilities(pos);
            OvenBlockEntity oven = level.isClientSide ? null : oven(level, pos, state);
            if (oven != null) {
                oven.comeApart();
            }
        }
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        settleOrphan(level, pos, state);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        settleOrphan(level, pos, state);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(WAS).block.defaultBlockState().getDrops(params);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        OvenBlockEntity oven = oven(level, pos, state);
        return oven != null && oven.use(player, hand, state.getValue(CELL)) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (settleOrphan(level, pos, state)) {
            return InteractionResult.CONSUME;
        }
        OvenBlockEntity oven = oven(level, pos, state);
        if (oven == null || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        oven.touch(player, state.getValue(CELL));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** What is thrown into the chimney comes to rest in its opening. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && state.getValue(CELL) == Cell.CHIMNEY && entity instanceof ItemEntity item && item.isAlive()) {
            OvenBlockEntity oven = oven(level, pos, state);
            if (oven != null) {
                oven.catchThrown(item);
            }
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Thaumation.OVEN_ITEM.get());
    }

    @Override
    public String getDescriptionId() {
        return Thaumation.OVEN.get().getDescriptionId();
    }

    @Override
    public List<Component> readout() {
        return sight.readout();
    }

    @Override
    public Vec3 readoutAnchor() {
        return sight.readoutAnchor();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(CELL)];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
