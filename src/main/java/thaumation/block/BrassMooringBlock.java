package thaumation.block;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaTransferFeedback;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaItemStorage;
import com.leclowndu93150.thaumaturge.api.essentia.ItemEssentiaTransferResult;
import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import thaumation.Thaumation;

public final class BrassMooringBlock extends TetheredBlock {
    public static final EnumProperty<Essence> ESSENCE = EnumProperty.create("essence", Essence.class);
    public static final int FULL = 4;
    /** How high the essentia stands in the glass. */
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, FULL);

    private static final MapCodec<BrassMooringBlock> CODEC = simpleCodec(BrassMooringBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 2, 14), Block.box(3.5, 2, 3.5, 12.5, 12.5, 12.5),
            Block.box(6, 12.5, 6, 10, 16, 10));

    public BrassMooringBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ESSENCE, Essence.NONE).setValue(LEVEL, 0));
    }

    @Override
    protected MapCodec<BrassMooringBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ESSENCE, LEVEL);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BrassMooringBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Thaumation.BRASS_MOORING_ENTITY.get(), BrassMooringBlockEntity::serverTick);
    }

    @Override
    @Nullable
    protected Component refusal(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring && mooring.inUse()
                ? message("in_use") : null;
    }

    static Component message(String key) {
        return Component.translatable("message.thaumation.mooring." + key);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring) {
            Component problem = mooring.moor();
            if (problem != null) {
                player.displayClientMessage(problem, true);
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack one = stack.copyWithCount(1);
        IEssentiaItemStorage vessel = stack.isEmpty() ? null : one.getCapability(EssentiaCapabilities.ITEM_STORAGE);
        if (vessel == null || vessel.contents().totalAmount() <= 0 || !(level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        Component problem = mooring.full() ? message("filled") : mooring.moor();
        if (problem == null) {
            problem = message("wrong_essentia");
            for (AspectInstance held : vessel.contents().entries()) {
                if (!mooring.drinks(held.aspect())) {
                    continue;
                }
                ItemEssentiaTransferResult poured = vessel.extract(held.aspect(), Math.min(held.amount(), mooring.room()));
                mooring.drink(held.aspect(), poured.amountMoved());
                if (poured.amountMoved() > 0) {
                    replaceOne(player, hand, stack, poured.resultingStack());
                    EssentiaTransferFeedback.playDrain(player, poured.resultingStack(), poured.amountMoved());
                }
                problem = mooring.status();
                break;
            }
        }
        player.displayClientMessage(problem, true);
        return ItemInteractionResult.CONSUME;
    }

    private static void replaceOne(Player player, InteractionHand hand, ItemStack stack, ItemStack with) {
        if (stack.getCount() == 1) {
            player.setItemInHand(hand, with);
        } else {
            stack.shrink(1);
            player.getInventory().placeItemBackInInventory(with);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Component problem = mooring.moor();
            player.displayClientMessage(problem != null ? problem : mooring.status(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring) {
            mooring.letGo();
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack item = new ItemStack(this);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BrassMooringBlockEntity mooring) {
            item.applyComponents(mooring.collectComponents());
        }
        return List.of(item);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Drunk drunk = stack.getOrDefault(Thaumation.DRUNK.get(), Drunk.NOTHING);
        lines.add((drunk.essence() == Essence.NONE
                ? Component.translatable("tooltip.thaumation.brass_mooring")
                : Component.translatable("tooltip.thaumation.brass_mooring." + drunk.essence().getSerializedName(), drunk.amount()))
                .withStyle(ChatFormatting.GRAY));
    }
}
