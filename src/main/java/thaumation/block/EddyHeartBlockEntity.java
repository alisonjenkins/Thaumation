package thaumation.block;

import com.google.common.math.LongMath;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.calling.Calling;
import thaumation.calling.CallingPayload;
import thaumation.calling.CallingSight;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;
import thaumation.storage.Packed;
import thaumation.storage.PackedStorm;
import thaumation.storage.StormContents;
import thaumation.storage.StormState;
import thaumation.storage.Vault;
import thaumation.stream.Flow;
import thaumation.stream.Streams;

public final class EddyHeartBlockEntity extends BlockEntity implements Clearable, IGogglesReadout {
    /** A new block reaches clients up to a tick after it is placed; items sent earlier would be lost. */
    private static final int SYNC_DELAY_TICKS = 2;
    private static final int MOORING_CHECK_TICKS = 20;
    private static final double TICKS_PER_MINUTE = 1200;

    private final StormContents contents = new StormContents(this::limits);
    /** What a Mooring does for the storm, known here so that it still counts while its chunk is not loaded. */
    private record Line(Essence gives, boolean runed) {
    }

    private final Map<BlockPos, Line> moorings = new LinkedHashMap<>();
    private final Streams streams = new Streams(this);
    private final Flow flow = new Flow();
    private StormState state = StormState.DEFAULT;
    private final CallingSight sight = new CallingSight();
    /** Made when somebody first asks for it. */
    @Nullable
    private UUID identity;
    @Nullable
    private Calling calling;
    private boolean callingBroken;
    private boolean joined;
    private boolean packed;
    private boolean sendAll = true;
    private int lopsided;
    private int age;

    private Map<Integer, ItemStack> shown = new LinkedHashMap<>();
    private Map<Integer, ItemStack> incoming = new LinkedHashMap<>();
    private int shownRevision;

    public EddyHeartBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.EDDY_HEART_ENTITY.get(), pos, state);
    }

    public Streams streams() {
        return streams;
    }

    /** Only ever filled where a player sees it. */
    public Flow flow() {
        return flow;
    }

    /** What goggles show here. Only the client knows its streams in this way. */
    @Override
    public List<Component> readout() {
        return state.awake() ? flow.readout() : List.of(quiet());
    }

    /** What it is, and whether it is awake. */
    public StormState state() {
        return state;
    }

    public boolean awake() {
        return state.awake();
    }

    public boolean gyre() {
        return state.gyre() && awake();
    }

    /** Says why a storm that is not awake does nothing. */
    public Component quiet() {
        if (calling != null) {
            return Component.translatable("message.thaumation.calling.under_way");
        }
        return Component.translatable("message.thaumation.eddy." + (state.phase() == StormState.Phase.WAITING ? "waiting" : "asleep"));
    }

    public void become(StormState next) {
        if (state.equals(next)) {
            return;
        }
        state = next;
        streams.wake();
        setChanged();
        if (level instanceof ServerLevel server) {
            PacketDistributor.sendToPlayersTrackingChunk(server, new ChunkPos(worldPosition), stateNow());
        }
    }

    /** Null while nobody calls. */
    @Nullable
    public Calling calling() {
        return calling;
    }

    public void call(Calling begun) {
        calling = begun;
        setChanged();
        showCalling();
    }

    /** The Calling is over. */
    public void called(boolean won) {
        calling = null;
        setChanged();
        showCalling();
        if (won) {
            become(state.as(StormState.Phase.WAITING));
        }
    }

    public void showCalling() {
        PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level, new ChunkPos(worldPosition), callingNow());
    }

    private CallingPayload callingNow() {
        return calling == null ? CallingPayload.over(worldPosition) : calling.shown();
    }

    /** Client only. */
    public CallingSight sight() {
        return sight;
    }

    /** The Moorings that a storm pulls at while it is called. */
    public List<BlockPos> pulled() {
        return level != null && level.isClientSide ? sight.pulled() : calling == null ? List.of() : calling.pulled();
    }

    /** Those that are there, and have drunk their fill. */
    public List<BlockPos> filledMoorings() {
        return moorings.keySet().stream().filter(pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring
                && mooring.full() && worldPosition.equals(mooring.heart())).toList();
    }

    void receive(StormState told, int lopsided) {
        state = told;
        this.lopsided = lopsided;
    }

    /** How many blocks from here a stream can go. */
    public int streamReach() {
        return gyre() ? Config.GYRE_REACH.get() : Config.STREAM_REACH.get();
    }

    /** Items a second that the streams move together. */
    public int streamRate() {
        return gyre() ? Config.GYRE_RATE.get() : Config.STREAM_RATE.get();
    }

    /** For when what is joined has changed, or the streams have begun or ceased to thirst. */
    public void streamsChanged() {
        setChanged();
        if (streams.web().size() > 0 != joined) {
            joined = !joined;
            invalidateCapabilities();
        }
    }

    public StormContents contents() {
        return contents;
    }

    public Vault.Limits limits() {
        return limitsWithout(null);
    }

    private Vault.Limits limitsWithout(@Nullable BlockPos mooring) {
        long kinds = gyre() ? Config.GYRE_KINDS.get() : Config.HEART_KINDS.get();
        long items = gyre() ? Config.GYRE_ITEMS.get() : Config.HEART_ITEMS.get();
        for (Map.Entry<BlockPos, Line> entry : moorings.entrySet()) {
            Line line = entry.getValue();
            if (entry.getKey().equals(mooring) || line.runed && !state.gyre()) {
                continue;
            }
            if (line.gives == Essence.ORDO) {
                kinds += (line.runed ? Config.RUNED_KINDS : Config.MOORING_KINDS).get();
            } else if (line.gives == Essence.VACUOS) {
                items = LongMath.saturatedAdd(items, (line.runed ? Config.RUNED_ITEMS : Config.MOORING_ITEMS).get());
            }
        }
        return new Vault.Limits((int) Math.min(kinds, StormContents.MAX_KINDS), items);
    }

    /** False if it has no line to spare. */
    boolean tie(BlockPos mooring, Essence gives, boolean runed) {
        if (!moorings.containsKey(mooring) && moorings.size() >= (gyre() ? Config.GYRE_MOORINGS : Config.MOORINGS).get()) {
            return false;
        }
        moorings.put(mooring.immutable(), new Line(gives, runed));
        setChanged();
        return true;
    }

    /** False if it has no line to this Mooring. */
    boolean keep(BlockPos mooring, Essence gives, boolean runed) {
        Line before = moorings.get(mooring);
        Line now = new Line(gives, runed);
        if (before != null && !before.equals(now)) {
            moorings.put(mooring.immutable(), now);
            setChanged();
        }
        return before != null;
    }

    void untie(BlockPos mooring) {
        if (moorings.remove(mooring) != null) {
            setChanged();
        }
    }

    boolean needs(BlockPos mooring) {
        Vault.Limits without = limitsWithout(mooring);
        return contents.vault().usedKinds() > without.kinds() || contents.vault().usedItems() > without.items();
    }

    /** How many full Moorings of a Gyre pull at it with none on the other side. The client is told. */
    public int lopsided() {
        return lopsided;
    }

    private void sway(ServerLevel level) {
        int now = !gyre() || !Config.GYRE_WOBBLES.get() ? 0 : Balance.lone(moorings.entrySet().stream()
                .filter(line -> line.getValue().gives != Essence.NONE)
                .map(line -> new Balance.Side(line.getKey().getX() - worldPosition.getX(), line.getKey().getZ() - worldPosition.getZ())).toList());
        if (now != lopsided) {
            lopsided = now;
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(worldPosition), stateNow());
        }
        if (lopsided > 0 && AuraHelper.getFluxSaturation(level, worldPosition) < Config.GYRE_WOBBLE_MOST.get()) {
            AuraHelper.addFlux(level, worldPosition, (float) (Config.GYRE_WOBBLE_FLUX.get() * lopsided * MOORING_CHECK_TICKS / TICKS_PER_MINUTE));
        }
    }

    private StormStatePayload stateNow() {
        return new StormStatePayload(worldPosition, state, lopsided);
    }

    /** A Mooring in a chunk that is not loaded still counts. */
    private void dropLostMoorings() {
        if (moorings.keySet().removeIf(pos -> level.isLoaded(pos)
                && !(level.getBlockEntity(pos) instanceof BrassMooringBlockEntity mooring && worldPosition.equals(mooring.heart())))) {
            setChanged();
        }
    }

    /** Returns what did not fit. */
    public ItemStack insert(ItemStack stack) {
        if (!awake()) {
            return stack;
        }
        ItemStack rest = contents.insert(stack, false, level.registryAccess());
        if (rest.getCount() != stack.getCount()) {
            streams.making().brought(ItemKey.of(stack), stack.getCount() - rest.getCount());
            setChanged();
        }
        return rest;
    }

    /** Why {@link #insert} left this over. */
    public Component whyFull(ItemStack rest) {
        if (!awake()) {
            return quiet();
        }
        Vault<ItemKey> vault = contents.vault();
        boolean roomForKind = vault.roomForKind(ItemKey.of(rest));
        return Component.translatable("message.thaumation.eddy." + (roomForKind ? "full_amount" : "full_kinds"));
    }

    /** Takes at most one full stack of the kind with that id. */
    public ItemStack extract(int id, int amount) {
        if (!awake()) {
            return ItemStack.EMPTY;
        }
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
        return level != null && level.isClientSide ? !shown.isEmpty() : !contents.isEmpty() || !streams.traffic().isEmpty();
    }

    /** True once the contents have left in an item, so the block must not drop a second one. */
    boolean packed() {
        return packed;
    }

    Packed pack() {
        packed = true;
        streams.gather();
        return PackedStorm.pack(((ServerLevel) level).getServer(), contents);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, EddyHeartBlockEntity storm) {
        if (++storm.age < SYNC_DELAY_TICKS) {
            return;
        }
        if (storm.age % MOORING_CHECK_TICKS == 0) {
            storm.dropLostMoorings();
            storm.sway((ServerLevel) level);
        }
        if (storm.callingBroken) {
            storm.callingBroken = false;
            storm.setChanged();
            Calling.spoil((ServerLevel) level, pos);
        }
        if (storm.calling != null) {
            storm.calling.tick((ServerLevel) level);
        }
        storm.streams.tick((ServerLevel) level);
        storm.streams.showNews((ServerLevel) level);
        Vault.Changes<ItemKey> changes = storm.contents.vault().drainChanges();
        boolean full = storm.sendAll;
        if (full) {
            storm.sendAll = false;
            PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level, new ChunkPos(pos), storm.stateNow());
            changes = storm.everything();
        } else if (changes.isEmpty()) {
            return;
        }
        for (StormItemsPayload p : StormItemsPayload.encode(pos, full, changes, level.registryAccess())) {
            PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level, new ChunkPos(pos), p);
        }
    }

    void sendAllTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, stateNow());
        PacketDistributor.sendToPlayer(player, callingNow());
        for (StormItemsPayload p : StormItemsPayload.encode(worldPosition, true, everything(), level.registryAccess())) {
            PacketDistributor.sendToPlayer(player, p);
        }
        streams.showAll(player);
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
        streams.load(tag, registries);
        state = tag.contains("state") ? StormState.CODEC.parse(NbtOps.INSTANCE, tag.get("state")).result().orElse(StormState.DEFAULT) : StormState.DEFAULT;
        callingBroken = tag.getBoolean("calling");
        joined = streams.web().size() > 0;
        moorings.clear();
        for (Tag line : tag.getList("moorings", Tag.TAG_COMPOUND)) {
            CompoundTag mooring = (CompoundTag) line;
            NbtUtils.readBlockPos(mooring, "pos").ifPresent(pos ->
                    moorings.put(pos, new Line(Essence.CODEC.byName(mooring.getString("essence"), Essence.NONE), mooring.getBoolean("runed"))));
        }
        identity = tag.hasUUID("identity") ? tag.getUUID("identity") : null;
        sendAll = true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        contents.save(tag, registries);
        streams.save(tag, registries);
        if (!state.equals(StormState.DEFAULT)) {
            tag.put("state", StormState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow());
        }
        if (calling != null || callingBroken) {
            tag.putBoolean("calling", true);
        }
        ListTag lines = new ListTag();
        moorings.forEach((pos, line) -> {
            CompoundTag mooring = new CompoundTag();
            mooring.put("pos", NbtUtils.writeBlockPos(pos));
            mooring.putString("essence", line.gives.getSerializedName());
            if (line.runed) {
                mooring.putBoolean("runed", true);
            }
            lines.add(mooring);
        });
        tag.put("moorings", lines);
        if (identity != null) {
            tag.putUUID("identity", identity);
        }
    }

    /** Tells this Heart from any other that will ever stand here. It does not go with the storm into an item. */
    public UUID identity() {
        if (identity == null) {
            identity = UUID.randomUUID();
            setChanged();
        }
        return identity;
    }

    public boolean is(UUID other) {
        return other.equals(identity);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        StormState was = input.get(Thaumation.STORM.get());
        if (was != null) {
            become(was);
        }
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
        streams.clear();
        setChanged();
    }
}
