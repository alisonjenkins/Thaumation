package thaumation.calling;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaJar;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import thaumation.block.Nearby;

/** The jars that a Calling drinks from. Each drink comes from a single jar. */
final class Jars {
    private Jars() {
    }

    static List<BlockPos> near(Level level, BlockPos heart, int reach) {
        return new ArrayList<>(Nearby.blockEntities(level, heart, reach).stream()
                .filter(entity -> entity.getBlockState().getBlock() instanceof IEssentiaJar)
                .map(entity -> entity.getBlockPos().immutable()).toList());
    }

    /** How many drinks of {@code size} there are of each thing. */
    static Map<Want, Integer> drinks(Level level, Collection<BlockPos> jars, int size) {
        Map<Want, Integer> drinks = new EnumMap<>(Want.class);
        for (Want want : Want.values()) {
            Holder<IAspect> aspect = want.aspect(level);
            drinks.put(want, aspect == null ? 0 : jars.stream().mapToInt(pos -> {
                IEssentiaStorage jar = at(level, pos);
                return jar == null ? 0 : jar.extract(aspect, Integer.MAX_VALUE, true) / size;
            }).sum());
        }
        return drinks;
    }

    /** Takes all of {@code size} from the nearest jar that has it and that is {@code allowed}, or nothing from any. */
    @Nullable
    static BlockPos drink(Level level, Collection<BlockPos> jars, BlockPos near, Want want, int size, Predicate<BlockPos> allowed) {
        Holder<IAspect> aspect = want.aspect(level);
        if (aspect == null) {
            return null;
        }
        List<BlockPos> nearest = new ArrayList<>(jars);
        nearest.sort(Comparator.comparingDouble(near::distSqr));
        for (BlockPos pos : nearest) {
            IEssentiaStorage jar = at(level, pos);
            if (jar != null && jar.extract(aspect, size, true) == size && allowed.test(pos)) {
                jar.extract(aspect, size, false);
                return pos;
            }
        }
        return null;
    }

    @Nullable
    private static IEssentiaStorage at(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof IEssentiaJar
                ? level.getCapability(EssentiaCapabilities.STORAGE, pos, Direction.UP) : null;
    }
}
