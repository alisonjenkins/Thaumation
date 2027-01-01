package thaumation.stream;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaPull;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import thaumation.essentia.Essentia;

/** Where the streams of one Eddy drink: every side of the Heart and of each Ring. */
public record MotusMouth(Streams streams) implements IEssentiaConduit {
    /** Null while nothing is joined, so that tubes do not reach for it. */
    @Nullable
    public static MotusMouth of(@Nullable Streams streams) {
        return streams == null || streams.web().size() == 0 ? null : new MotusMouth(streams);
    }

    static Holder<IAspect> motus(Level level) {
        return Aspects.resolve(level, TTAspects.MOTUS);
    }

    static boolean isMotus(Holder<IAspect> aspect) {
        return aspect.is(TTAspects.MOTUS);
    }

    @Override
    public int insert(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        return isMotus(aspect) && receivesOn(side) ? streams.drink(amount, simulate) : 0;
    }

    @Override
    public int extract(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        return 0;
    }

    @Override
    @Nullable
    public Holder<IAspect> heldAspect(@Nullable Direction side) {
        return streams.motus() == 0 ? null : motus(streams.level());
    }

    @Override
    public int heldAmount(@Nullable Direction side) {
        return streams.motus();
    }

    @Override
    public EssentiaPull pull(@Nullable Direction side) {
        return side != null && !receivesOn(side) || streams.thirst() == 0
                ? EssentiaPull.NONE : EssentiaPull.of(motus(streams.level()), Essentia.PULL);
    }

    @Override
    public int pullThreshold() {
        return 0;
    }

    @Override
    public boolean releasesOn(Direction side) {
        return false;
    }

    @Override
    public boolean receivesOn(Direction side) {
        return streams.web().size() > 0;
    }

    @Override
    public boolean connectsOn(Direction side) {
        return receivesOn(side);
    }
}
