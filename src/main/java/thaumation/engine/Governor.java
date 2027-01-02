package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import thaumation.Config;

/** Rests the Engine in bad air. It starts again at a kinder level than it stopped at, so it never flickers. */
public final class Governor {
    private Governor() {
    }

    /** Whether there is too much flux to go on, or to start again. */
    public static boolean foul(Level level, BlockPos pos, boolean resting) {
        return AuraHelper.getFluxSaturation(level, pos) >= (resting ? Config.ENGINE_FLUX_START : Config.ENGINE_FLUX_STOP).get();
    }

    /** Why the Engine should rest, or null. {@code needed} is the vis that the next piece of work takes. */
    @Nullable
    static EngineState rest(Level level, BlockPos pos, boolean resting, int needed) {
        if (foul(level, pos, resting)) {
            return EngineState.FLUX;
        }
        float vis = AuraHelper.getVis(level, pos);
        double low = AuraHelper.getAuraBase(level, pos) * (resting ? Config.ENGINE_VIS_START : Config.ENGINE_VIS_STOP).get();
        return vis <= low || vis < needed ? EngineState.VIS : null;
    }
}
