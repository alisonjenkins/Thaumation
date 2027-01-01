package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaPull;
import com.leclowndu93150.thaumaturge.api.essentia.IAspectQuery;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import javax.annotation.Nullable;
import thaumation.block.EssentiaEngineBlock;
import thaumation.essentia.Essentia;

/** Where tubes meet one part of an Engine. Essentia only goes in. */
public record EngineSocket(EssentiaEngineBlockEntity engine, int part) implements IEssentiaConduit, IAspectQuery {
    @Nullable
    public static EngineSocket at(Level level, BlockPos pos, BlockState state) {
        EssentiaEngineBlockEntity engine = EssentiaEngineBlock.engine(level, pos, state);
        return engine == null ? null : new EngineSocket(engine, state.getValue(EssentiaEngineBlock.PART));
    }

    @Override
    public int insert(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        return receivesOn(side) ? engine.drink(aspect, amount, simulate) : 0;
    }

    @Override
    public int extract(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        return 0;
    }

    @Override
    @Nullable
    public Holder<IAspect> heldAspect(@Nullable Direction side) {
        return engine.aspect();
    }

    @Override
    public int heldAmount(@Nullable Direction side) {
        return engine.amount();
    }

    @Override
    public EssentiaPull pull(@Nullable Direction side) {
        if (side != null && !receivesOn(side) || engine.room() == 0) {
            return EssentiaPull.NONE;
        }
        return engine.aspect() == null ? EssentiaPull.any(Essentia.PULL) : EssentiaPull.of(engine.aspect(), Essentia.PULL);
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
        return EssentiaEngineBlock.socket(part, side);
    }

    @Override
    public boolean connectsOn(Direction side) {
        return receivesOn(side);
    }

    @Override
    public AspectList queryAspects() {
        return engine.aspect() == null ? AspectList.EMPTY : AspectList.EMPTY.add(engine.aspect(), engine.amount());
    }
}
