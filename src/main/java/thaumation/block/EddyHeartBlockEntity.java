package thaumation.block;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;
import thaumation.storage.Packed;
import thaumation.storage.PackedStorm;
import thaumation.storage.StormContents;
import thaumation.storage.Vault;

public final class EddyHeartBlockEntity extends BlockEntity implements Clearable {
    /** A new block reaches clients up to a tick after it is placed; items sent earlier would be lost. */
    private static final int SYNC_DELAY_TICKS = 2;

    private final StormContents contents = new StormContents(this::limits);
    private boolean packed;
    private boolean sendAll = true;
    private int age;

    private Map<Integer, ItemStack> shown = new LinkedHashMap<>();
    private Map<Integer, ItemStack> incoming = new LinkedHashMap<>();
    private int shownRevision;

    public EddyHeartBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.EDDY_HEART_ENTITY.get(), pos, state);
    }

    public StormContents contents() {
        return contents;
    }

    private Vault.Limits limits() {
        return new Vault.Limits(Config.HEART_KINDS.get(), Config.HEART_ITEMS.get());
    }

    /** Returns what did not fit. */
    public ItemStack insert(ItemStack stack) {
        ItemStack rest = contents.insert(stack, false, level.registryAccess());
        if (rest.getCount() != stack.getCount()) {
            setChanged();
        }
        return rest;
    }

    /** Takes at most one full stack of the kind with that id. */
    public ItemStack extract(int id, int amount) {
        ItemStack taken = contents.extract(id, amount, false);
        if (!taken.isEmpty()) {
            setChanged();
        }
        return taken;
    }

    /** Client only: id to item, one per stored kind. */
    public Map<Integer, ItemStack> shown() {
        return Collections.unmodifiableMap(shown);
    }

    /** Client only: changes whenever {@link #shown} does. */
    public int shownRevision() {
        return shownRevision;
    }

    boolean holdsAnything() {
        return level != null && level.isClientSide ? !shown.isEmpty() : !contents.isEmpty();
    }

    /** True once the contents have left in an item, so the block must not drop a second one. */
    boolean packed() {
        return packed;
    }

    Packed pack() {
        packed = true;
        return PackedStorm.pack(((ServerLevel) level).getServer(), contents);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, EddyHeartBlockEntity storm) {
        if (++storm.age < SYNC_DELAY_TICKS) {
            return;
        }
        Vault.Changes<ItemKey> changes = storm.contents.vault().drainChanges();
        boolean full = storm.sendAll;
        if (full) {
            storm.sendAll = false;
            changes = storm.everything();
        } else if (changes.isEmpty()) {
            return;
        }
        for (StormItemsPayload p : StormItemsPayload.encode(pos, full, changes, level.registryAccess())) {
            PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level, new ChunkPos(pos), p);
        }
    }

    void sendAllTo(ServerPlayer player) {
        for (StormItemsPayload p : StormItemsPayload.encode(worldPosition, true, everything(), level.registryAccess())) {
            PacketDistributor.sendToPlayer(player, p);
        }
    }

    private Vault.Changes<ItemKey> everything() {
        return new Vault.Changes<>(contents.vault().entries(), List.of());
    }

    void receive(StormItemsPayload payload) {
        if (payload.reset()) {
            incoming = new LinkedHashMap<>();
        } else if (incoming == null) {
            incoming = new LinkedHashMap<>(shown);
        }
        payload.removed().forEach(incoming::remove);
        payload.forEachAdded(level.registryAccess(), k -> incoming.put(k.id(), k.stack()));
        if (payload.last()) {
            shown = incoming;
            incoming = null;
            shownRevision++;
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        contents.load(tag, registries);
        sendAll = true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        contents.save(tag, registries);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Packed from = input.get(Thaumation.PACKED.get());
        if (from != null && level instanceof ServerLevel server) {
            CompoundTag saved = PackedStorm.take(server.getServer(), from.id());
            if (saved != null) {
                contents.load(saved, server.registryAccess());
                sendAll = true;
                setChanged();
            }
        }
    }

    /** Lets /clone move and /setblock replace without leaving the items behind as drops. */
    @Override
    public void clearContent() {
        contents.clear();
        setChanged();
    }
}
