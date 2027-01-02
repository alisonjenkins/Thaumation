package thaumation.client;

import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import thaumation.block.EssentiaEngineBlock;
import thaumation.engine.EssentiaEngineBlockEntity;

/** Lets goggles read an Engine whichever of its parts they look at. They ask the block, and do not say where it is. */
final class EngineSight implements IGogglesReadout {
    private final Minecraft minecraft = Minecraft.getInstance();

    @Override
    public List<Component> readout() {
        EssentiaEngineBlockEntity engine = engine();
        return engine == null ? List.of() : engine.readout();
    }

    @Override
    public Vec3 readoutAnchor() {
        EssentiaEngineBlockEntity engine = engine();
        return engine == null ? Vec3.ZERO : engine.readoutAnchor().add(Vec3.atLowerCornerOf(engine.getBlockPos().subtract(looked())));
    }

    @Nullable
    private BlockPos looked() {
        return minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null;
    }

    @Nullable
    private EssentiaEngineBlockEntity engine() {
        BlockPos pos = looked();
        if (pos == null || minecraft.level == null) {
            return null;
        }
        BlockState state = minecraft.level.getBlockState(pos);
        return state.getBlock() instanceof EssentiaEngineBlock ? EssentiaEngineBlock.engine(minecraft.level, pos, state) : null;
    }
}
