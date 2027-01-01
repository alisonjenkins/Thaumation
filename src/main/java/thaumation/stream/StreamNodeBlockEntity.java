package thaumation.stream;

import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import thaumation.block.EddyHeartBlockEntity;

/** A Ring or a Spout. It remembers its Heart, but the Heart's own list decides what belongs to it. */
public abstract class StreamNodeBlockEntity extends BlockEntity implements IGogglesReadout {
    @Nullable
    private BlockPos heart;

    protected StreamNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** True if streams end here. */
    public abstract boolean isEnd();

    @Nullable
    public BlockPos heart() {
        return heart;
    }

    /** The streams that this is part of, or null if there are none or their Heart is not loaded. */
    @Nullable
    public Streams streams() {
        return heart != null && level != null && level.isLoaded(heart) && level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm
                && storm.streams().web().contains(worldPosition) ? storm.streams() : null;
    }

    void setHeart(@Nullable BlockPos heart) {
        if (!Objects.equals(heart, this.heart)) {
            this.heart = heart;
            invalidateCapabilities();
            sync();
        }
    }

    void removed() {
        Streams streams = streams();
        if (streams != null) {
            streams.lose((ServerLevel) level, worldPosition);
        }
    }

    /** What goggles show here. */
    @Override
    public List<Component> readout() {
        return heart != null && level != null && level.isLoaded(heart) && level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm
                ? storm.flow().readout() : List.of();
    }

    protected void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        heart = NbtUtils.readBlockPos(tag, "heart").orElse(null);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (heart != null) {
            tag.put("heart", NbtUtils.writeBlockPos(heart));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
