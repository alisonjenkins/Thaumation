package thaumation.block;

import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;
import thaumation.Thaumation;
import thaumation.engine.EngineMenu;
import thaumation.engine.EssentiaEngineBlockEntity;

/** Two blocks wide, two deep and three high. Part 0, at the lowest corner, is the only one that holds anything. */
public final class EssentiaEngineBlock extends BaseEntityBlock implements IGogglesReadout {
    public static final int PARTS = 12;
    private static final int LAYER = 4;
    /** Bit 0 is east, bit 1 is south, and each four are one block higher. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);

    private static final MapCodec<EssentiaEngineBlock> CODEC = simpleCodec(EssentiaEngineBlock::new);
    /** As doors and beds do: tell clients, but let no part drop anything for its neighbours' sake. */
    private static final int QUIETLY = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS;
    private static final VoxelShape[] SOLID = new VoxelShape[PARTS];
    private static final VoxelShape[] OUTLINE = new VoxelShape[PARTS];

    /** Set by the client, the only one that knows which Engine is looked at. */
    public static IGogglesReadout sight = List::of;

    static {
        for (int part = 0; part < PARTS; part++) {
            int layer = part / LAYER;
            SOLID[part] = layer == 0 ? Shapes.or(Block.box(0, 0, 0, 16, 3, 16), inner(part, 12.5, 15)) : Shapes.empty();
            OUTLINE[part] = layer == 0 ? SOLID[part] : inner(part, 9, layer == 1 ? 16 : 12);
        }
    }

    public EssentiaEngineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, 0));
    }

    private static VoxelShape inner(int part, double width, double height) {
        double x = (part & 1) == 0 ? 16 - width : 0;
        double z = (part & 2) == 0 ? 16 - width : 0;
        return Block.box(x, 0, z, x + width, height, z + width);
    }

    public static BlockPos part(BlockPos origin, int part) {
        return origin.offset(part & 1, part / LAYER, part >> 1 & 1);
    }

    private static BlockPos origin(BlockPos pos, int part) {
        return pos.offset(-(part & 1), -(part / LAYER), -(part >> 1 & 1));
    }

    /** Whether essentia can enter this part from this side: outwards to the east and west, and from below. */
    public static boolean socket(int part, Direction side) {
        return part < LAYER && (side == Direction.DOWN || side == ((part & 1) == 0 ? Direction.WEST : Direction.EAST));
    }

    /** The Engine that this part belongs to, or null if it is gone or out of reach. */
    @Nullable
    public static EssentiaEngineBlockEntity engine(Level level, BlockPos pos, BlockState state) {
        BlockPos origin = origin(pos, state.getValue(PART));
        return level.isLoaded(origin) && level.getBlockEntity(origin) instanceof EssentiaEngineBlockEntity engine ? engine : null;
    }

    private static boolean orphan(Level level, BlockPos pos, BlockState state) {
        return level.isLoaded(origin(pos, state.getValue(PART))) && engine(level, pos, state) == null;
    }

    /** False when a part is missing. Parts out of reach are given the benefit of the doubt. */
    public static boolean whole(Level level, BlockPos origin) {
        for (int i = 0; i < PARTS; i++) {
            BlockPos pos = part(origin, i);
            if (level.isLoaded(pos) && !isPart(level.getBlockState(pos), i)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPart(BlockState state, int part) {
        return state.getBlock() instanceof EssentiaEngineBlock && state.getValue(PART) == part;
    }

    @Override
    protected MapCodec<EssentiaEngineBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new EssentiaEngineBlockEntity(pos, state) : null;
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Thaumation.ESSENTIA_ENGINE_ENTITY.get(), EssentiaEngineBlockEntity::serverTick);
    }

    /** Tries the four ways to cover the clicked block, first the one that leads away from the player. */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction ahead = context.getHorizontalDirection();
        Direction right = ahead.getClockWise();
        int away = (ahead == Direction.WEST || right == Direction.WEST ? 1 : 0) | (ahead == Direction.NORTH || right == Direction.NORTH ? 2 : 0);
        for (int flip = 0; flip < LAYER; flip++) {
            BlockState state = defaultBlockState().setValue(PART, away ^ flip);
            if (fits(context, origin(context.getClickedPos(), away ^ flip))) {
                return state;
            }
        }
        if (!context.getLevel().isClientSide && context.getPlayer() != null) {
            context.getPlayer().displayClientMessage(Component.translatable("message.thaumation.engine.no_room"), true);
        }
        return null;
    }

    private boolean fits(BlockPlaceContext context, BlockPos origin) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        for (int i = 0; i < PARTS; i++) {
            BlockPos pos = part(origin, i);
            BlockState state = defaultBlockState().setValue(PART, i);
            if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context) || player != null && !level.mayInteract(player, pos)
                    || !level.isUnobstructed(state, pos, CollisionContext.empty())) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        BlockPos origin = origin(pos, state.getValue(PART));
        for (int i = 0; i < PARTS; i++) {
            BlockPos other = part(origin, i);
            if (!other.equals(pos)) {
                level.setBlock(other, state.setValue(PART, i), Block.UPDATE_ALL);
            }
        }
        if (placer instanceof Player player && level.getBlockEntity(origin) instanceof EssentiaEngineBlockEntity engine) {
            engine.claim(player);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        level.invalidateCapabilities(pos);
    }

    /** However one part goes, the others go with it, and the Engine lets go of what it holds once. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (state.is(newState.getBlock()) && state.getValue(PART).equals(newState.getValue(PART))) {
            return;
        }
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof EssentiaEngineBlockEntity engine) {
            engine.letGo();
        }
        super.onRemove(state, level, pos, newState, moving);
        level.invalidateCapabilities(pos);
        if (!level.isClientSide) {
            BlockPos origin = origin(pos, state.getValue(PART));
            for (int i = 0; i < PARTS; i++) {
                BlockPos other = part(origin, i);
                if (!other.equals(pos) && level.isLoaded(other) && isPart(level.getBlockState(other), i)) {
                    level.setBlock(other, Blocks.AIR.defaultBlockState(), QUIETLY);
                }
            }
        }
    }

    /** Whichever part is broken drops the Engine; the others are only cleared away, and a part with no Engine is worth nothing. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Vec3 at = params.getOptionalParameter(LootContextParams.ORIGIN);
        BlockPos pos = at == null ? null : BlockPos.containing(at);
        boolean left = pos != null && params.getLevel().getBlockState(pos) == state && orphan(params.getLevel(), pos, state);
        return left ? List.of() : List.of(new ItemStack(this));
    }

    /** A part left behind by something that moved or erased the rest is worth nothing. */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        clearOrphan(state, level, pos);
    }

    /** By the time a player's harvest asks for drops, the block is gone and no longer tells that it was left behind. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        return !clearOrphan(state, level, pos) && super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        clearOrphan(state, level, pos);
    }

    private static boolean clearOrphan(BlockState state, Level level, BlockPos pos) {
        boolean orphan = !level.isClientSide && orphan(level, pos, state);
        if (orphan) {
            level.removeBlock(pos, false);
        }
        return orphan;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        EssentiaEngineBlockEntity engine = engine(level, pos, state);
        if (engine != null && NameTag.names(stack)) {
            if (!level.isClientSide) {
                engine.name(player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (engine == null || !EssentiaEngineBlockEntity.pours(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        player.displayClientMessage(engine.pour(player, hand), true);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (clearOrphan(state, level, pos)) {
            return InteractionResult.CONSUME;
        }
        EssentiaEngineBlockEntity engine = engine(level, pos, state);
        if (engine != null && !level.isClientSide) {
            engine.claim(player);
            if (player.isSecondaryUseActive()) {
                player.displayClientMessage(engine.spill(), true);
            } else {
                BlockPos origin = engine.getBlockPos();
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new EngineMenu(id, inventory, origin),
                        engine.name() == null ? Component.translatable("block.thaumation.essentia_engine") : engine.name()), origin);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        return OUTLINE[state.getValue(PART)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SOLID[state.getValue(PART)];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == 0 ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }
}
