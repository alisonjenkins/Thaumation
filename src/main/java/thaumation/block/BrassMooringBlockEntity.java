package thaumation.block;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaPull;
import com.leclowndu93150.thaumaturge.api.essentia.IAspectQuery;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaTransfer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import thaumation.Config;
import thaumation.Thaumation;

public final class BrassMooringBlockEntity extends BlockEntity implements IEssentiaConduit, IAspectQuery {
    /** As hard as Thaumaturge's own machines pull. */
    private static final int PULL = 128;
    /** Until it has tasted one, it calls for each essence in turn, long enough for the call to cross a run of tubes. */
    private static final int CALL_TICKS = 100;
    private static final int MOOR_TICKS = 20;
    private static final int SHOW_TICKS = 10;

    private Drunk drunk = Drunk.NOTHING;
    @Nullable
    private BlockPos heart;
    private boolean changed;

    public BrassMooringBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.BRASS_MOORING_ENTITY.get(), pos, state);
    }

    public Drunk drunk() {
        return drunk;
    }

    @Nullable
    public BlockPos heart() {
        return heart;
    }

    boolean full() {
        return drunk.amount() >= Config.MOORING_ESSENTIA.get();
    }

    int room() {
        return Math.max(0, Config.MOORING_ESSENTIA.get() - drunk.amount());
    }

    /** What it does for the storm: nothing until it is full. */
    private Essence gives() {
        return full() ? drunk.essence() : Essence.NONE;
    }

    boolean drinks(@Nullable Holder<IAspect> aspect) {
        Essence essence = Essence.of(aspect);
        return essence != Essence.NONE && (drunk.essence() == Essence.NONE || drunk.essence() == essence);
    }

    void drink(Holder<IAspect> aspect, int amount) {
        if (amount <= 0) {
            return;
        }
        drunk = new Drunk(Essence.of(aspect), drunk.amount() + amount);
        changed = true;
        setChanged();
        if (full()) {
            moor();
            show();
        }
    }

    Component status() {
        return full() ? BrassMooringBlock.message("filled")
                : Component.translatable("message.thaumation.mooring.drinking", drunk.amount(), Config.MOORING_ESSENTIA.get());
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, BrassMooringBlockEntity mooring) {
        long time = level.getGameTime() + pos.hashCode();
        if (Math.floorMod(time, MOOR_TICKS) == 0) {
            mooring.moor();
        }
        if (mooring.heart != null && !mooring.full()) {
            mooring.drinkFromNeighbours();
        }
        if (mooring.changed && Math.floorMod(time, SHOW_TICKS) == 0) {
            mooring.show();
        }
    }

    /** Tubes and jars never push, so whoever wants essentia has to draw it. */
    private void drinkFromNeighbours() {
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (!connectsOn(side) || !level.isLoaded(next)) {
                continue;
            }
            Direction theirs = side.getOpposite();
            IEssentiaConduit from = EssentiaAccess.conduit(level, next, theirs);
            if (from == null || !from.connectsOn(theirs) || from.pull(theirs).strength() >= PULL || from.pullThreshold() > PULL) {
                continue;
            }
            Holder<IAspect> offered = from.heldAspect(theirs);
            if (drinks(offered)) {
                EssentiaTransfer.transfer(from, theirs, this, side, offered, 1, false);
            }
        }
    }

    private void show() {
        changed = false;
        int height = full() ? BrassMooringBlock.FULL : Mth.clamp(
                Mth.ceil(drunk.amount() * (float) BrassMooringBlock.FULL / Config.MOORING_ESSENTIA.get()), 0, BrassMooringBlock.FULL - 1);
        BlockState before = getBlockState();
        BlockState after = before.setValue(BrassMooringBlock.ESSENCE, drunk.essence()).setValue(BrassMooringBlock.LEVEL, height);
        if (after != before) {
            level.setBlock(worldPosition, after, Block.UPDATE_CLIENTS);
        }
        level.sendBlockUpdated(worldPosition, before, after, Block.UPDATE_CLIENTS);
    }

    /** Ties it to the nearest Heart that will have it, if it is not tied already. Returns what is in the way, or null. */
    @Nullable
    Component moor() {
        if (heart != null) {
            if (!level.isLoaded(heart) || level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm && storm.keep(worldPosition, gives())) {
                return null;
            }
            heart = null;
            setChanged();
        }
        String problem = "no_heart";
        for (EddyHeartBlockEntity storm : heartsInReach()) {
            String why = !clearTo(storm.getBlockPos()) ? "obstructed" : !storm.tie(worldPosition, gives()) ? "too_many" : null;
            if (why == null) {
                heart = storm.getBlockPos();
                setChanged();
                return null;
            }
            if (problem.equals("no_heart")) {
                problem = why;
            }
        }
        return BrassMooringBlock.message(problem);
    }

    private List<EddyHeartBlockEntity> heartsInReach() {
        int reach = Config.MOORING_REACH.get();
        List<EddyHeartBlockEntity> found = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(worldPosition.getX() - reach); x <= SectionPos.blockToSectionCoord(worldPosition.getX() + reach); x++) {
            for (int z = SectionPos.blockToSectionCoord(worldPosition.getZ() - reach); z <= SectionPos.blockToSectionCoord(worldPosition.getZ() + reach); z++) {
                if (level.hasChunk(x, z)) {
                    for (BlockEntity entity : level.getChunk(x, z).getBlockEntities().values()) {
                        if (entity instanceof EddyHeartBlockEntity storm && storm.getBlockPos().closerThan(worldPosition, reach + 0.01)) {
                            found.add(storm);
                        }
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(storm -> storm.getBlockPos().distSqr(worldPosition)));
        return found;
    }

    private boolean clearTo(BlockPos storm) {
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (side != Direction.DOWN && level.getBlockState(next).isCollisionShapeFullBlock(level, next)) {
                return false;
            }
        }
        Vec3 from = Vec3.atCenterOf(worldPosition);
        Vec3 to = Vec3.atCenterOf(storm);
        return BlockGetter.traverseBlocks(from, to, level, (l, pos) -> {
            boolean end = pos.equals(worldPosition) || pos.equals(storm);
            return end || l.getBlockState(pos).getCollisionShape(l, pos).clip(from, to, pos) == null ? null : false;
        }, l -> true);
    }

    /** True while the storm holds more than it could without this. */
    boolean inUse() {
        if (level == null || level.isClientSide || heart == null || gives() == Essence.NONE) {
            return false;
        }
        return !level.isLoaded(heart) || level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm && storm.needs(worldPosition);
    }

    void letGo() {
        if (heart != null && level.isLoaded(heart) && level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm) {
            storm.untie(worldPosition);
        }
    }

    @Override
    public int insert(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        if (heart == null || amount <= 0 || !receivesOn(side) || !drinks(aspect)) {
            return 0;
        }
        int taken = Math.min(amount, room());
        if (!simulate) {
            drink(aspect, taken);
        }
        return taken;
    }

    @Override
    public int roomFor(Holder<IAspect> aspect, Direction side) {
        return insert(aspect, Integer.MAX_VALUE, side, true);
    }

    @Override
    public int extract(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        return 0;
    }

    @Override
    @Nullable
    public Holder<IAspect> heldAspect(@Nullable Direction side) {
        return drunk.essence().aspect(level);
    }

    @Override
    public int heldAmount(@Nullable Direction side) {
        return drunk.amount();
    }

    @Override
    public EssentiaPull pull(@Nullable Direction side) {
        if (level == null || heart == null || full() || side != null && !receivesOn(side)) {
            return EssentiaPull.NONE;
        }
        Essence wanted = drunk.essence() != Essence.NONE ? drunk.essence()
                : level.getGameTime() / CALL_TICKS % 2 == 0 ? Essence.ORDO : Essence.VACUOS;
        return EssentiaPull.of(wanted.aspect(level), PULL);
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
        return connectsOn(side);
    }

    /** The line to the storm leaves from the top. */
    @Override
    public boolean connectsOn(Direction side) {
        return side != null && side != Direction.UP;
    }

    @Override
    public AspectList queryAspects() {
        Holder<IAspect> aspect = heldAspect(null);
        return aspect == null ? AspectList.EMPTY : AspectList.EMPTY.add(aspect, drunk.amount());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        drunk = Drunk.CODEC.parse(NbtOps.INSTANCE, tag.get("drunk")).result().orElse(Drunk.NOTHING);
        heart = NbtUtils.readBlockPos(tag, "heart").orElse(null);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("drunk", Drunk.CODEC.encodeStart(NbtOps.INSTANCE, drunk).getOrThrow());
        if (heart != null) {
            tag.put("heart", NbtUtils.writeBlockPos(heart));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        drunk = input.getOrDefault(Thaumation.DRUNK.get(), Drunk.NOTHING);
        changed = true;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (drunk.amount() > 0) {
            components.set(Thaumation.DRUNK.get(), drunk);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("drunk");
    }
}
