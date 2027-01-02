package thaumation.lunar;

import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;

/** For data that is of use only while Lunar Minds think: {@code "type": "thaumation:minds_awake"}. */
public record MindsAwake() implements ICondition {
    public static final MapCodec<MindsAwake> CODEC = MapCodec.unit(new MindsAwake());

    @Override
    public boolean test(IContext context) {
        return ComputerCraftVersion.loaded() != null && ComputerCraftVersion.fits(ComputerCraftVersion.loaded());
    }

    @Override
    public MapCodec<MindsAwake> codec() {
        return CODEC;
    }
}
