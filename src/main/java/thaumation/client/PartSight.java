package thaumation.client;

import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import thaumation.block.EssentiaEngineBlock;
import thaumation.block.OvenPartBlock;

/** Lets goggles read an Engine or an Oven whichever of its parts they look at. They ask the block, and do not say where it is. */
final class PartSight implements IGogglesReadout {
    private final Minecraft minecraft = Minecraft.getInstance();

    @Override
    public List<Component> readout() {
        BlockEntity whole = whole();
        return whole instanceof IGogglesReadout tells ? tells.readout() : List.of();
    }

    @Override
    public Vec3 readoutAnchor() {
        BlockEntity whole = whole();
        return whole instanceof IGogglesReadout tells ? tells.readoutAnchor().add(Vec3.atLowerCornerOf(whole.getBlockPos().subtract(looked()))) : Vec3.ZERO;
    }

    @Nullable
    private BlockPos looked() {
        return minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null;
    }

    @Nullable
    private BlockEntity whole() {
        BlockPos pos = looked();
        if (pos == null || minecraft.level == null) {
            return null;
        }
        BlockState state = minecraft.level.getBlockState(pos);
        return state.getBlock() instanceof EssentiaEngineBlock ? EssentiaEngineBlock.engine(minecraft.level, pos, state)
                : state.getBlock() instanceof OvenPartBlock ? OvenPartBlock.oven(minecraft.level, pos, state) : null;
    }
}
