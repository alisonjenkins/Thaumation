package thaumation.oven;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Thaumaturge's API says nothing of its bellows, so all that is known of them is here: what their block shows. */
final class Bellows {
    static final ResourceLocation BLOCK = ResourceLocation.fromNamespaceAndPath("thaumaturge", "bellows");
    static final int MOST = 3;

    private Bellows() {
    }

    /** How many blow at this Oven, from its left, its right and its back, down at its foot. */
    static int count(Level level, BlockPos fire, Direction front) {
        int count = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = fire.below().relative(side, 2);
            if (side != front && level.isLoaded(pos) && blows(level.getBlockState(pos), side.getOpposite())) {
                count++;
            }
        }
        return count;
    }

    private static boolean blows(BlockState state, Direction towards) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(BLOCK)
                && shows(state, "facing", towards) && !shows(state, "enabled", false);
    }

    private static boolean shows(BlockState state, String name, Object value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property != null && state.getValue(property).equals(value);
    }
}
