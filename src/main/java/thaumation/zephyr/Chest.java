package thaumation.zephyr;

import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Thaumation;

/** A chest or barrel as its owner sees it: the two halves of a double chest are one. */
public record Chest(BlockPos pos, @Nullable BlockPos otherHalf) {
    public static final TagKey<Block> KNOWN = tag("zephyr_knows");
    public static final TagKey<Block> IGNORED = tag("zephyr_ignores");

    /** The chest at this place, or null if there is none, its other half is not loaded, or its loot is still to be made. */
    @Nullable
    public static Chest at(Level level, BlockPos pos) {
        return at(level, pos, state -> state.is(KNOWN) && !state.is(IGNORED));
    }

    /** The same for anything that is {@code wanted}, as most things have no second half. */
    @Nullable
    public static Chest at(Level level, BlockPos pos, Predicate<BlockState> wanted) {
        if (!usable(level, pos, wanted)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        ChestType type = chestType(state);
        if (type == ChestType.SINGLE || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return new Chest(pos.immutable(), null);
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos other = pos.relative(type == ChestType.LEFT ? facing.getClockWise() : facing.getCounterClockWise());
        if (!usable(level, other, wanted)) {
            return null;
        }
        BlockState otherState = level.getBlockState(other);
        if (!otherState.is(state.getBlock()) || chestType(otherState) != type.getOpposite()) {
            return new Chest(pos.immutable(), null);
        }
        return pos.compareTo(other) < 0 ? new Chest(pos.immutable(), other) : new Chest(other, pos.immutable());
    }

    /** Looked up afresh each time, as the chest may have been broken, joined or split since. */
    @Nullable
    public IItemHandler contents(Level level) {
        return equals(at(level, pos)) ? level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) : null;
    }

    public double distanceTo(BlockPos from) {
        double distance = pos.distSqr(from);
        return otherHalf == null ? distance : Math.min(distance, otherHalf.distSqr(from));
    }

    private static boolean usable(Level level, BlockPos pos, Predicate<BlockState> wanted) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return wanted.test(state)
                && !(level.getBlockEntity(pos) instanceof RandomizableContainer loot && loot.getLootTable() != null);
    }

    /** Mods have chests in two halves with a property of their own, so it is found by what it holds. */
    private static ChestType chestType(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (state.getValue(property) instanceof ChestType type) {
                return type;
            }
        }
        return ChestType.SINGLE;
    }

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Thaumation.ID, name));
    }
}
