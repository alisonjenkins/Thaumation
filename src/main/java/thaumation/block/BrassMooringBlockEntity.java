package thaumation.block;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaPull;
import com.leclowndu93150.thaumaturge.api.essentia.IAspectQuery;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.essentia.Essentia;

public final class BrassMooringBlockEntity extends BlockEntity implements IEssentiaConduit, IAspectQuery {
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

    public boolean full() {
        return drunk.amount() >= Config.MOORING_ESSENTIA.get();
    }

    int room() {
        return Math.max(0, Config.MOORING_ESSENTIA.get() - drunk.amount());
    }

    /** What it does for the storm: nothing until it is full. */
    private Essence gives() {
        return full() ? drunk.essence() : Essence.NONE;
    }

    public boolean runed() {
        return getBlockState().getBlock() instanceof BrassMooringBlock block && block.runed();
    }

    /** Why a Runed Mooring cannot take its place now, or null. */
    @Nullable
    Component refusesRunes() {
        if (heart == null) {
            return null;
        }
        if (!level.isLoaded(heart) || !(level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm) || !storm.state().gyre()) {
            return BrassMooringBlock.message("needs_gyre");
        }
        return storm.calling() != null ? storm.quiet() : null;
    }

    /** Becomes in one go what stood here before, so that the storm never misses it. */
    void takeOver(BrassMooringBlockEntity before) {
        drunk = before.drunk;
        heart = before.heart;
        moor();
        changed = true;
        setChanged();
        show();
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
        if (mooring.heart != null && !mooring.full() && !mooring.calledFor()) {
            Essentia.draw(level, pos, mooring, mooring::drinks);
        }
        if (mooring.changed && Math.floorMod(time, SHOW_TICKS) == 0) {
            mooring.show();
        }
    }

    /** A Calling counts on what the jars hold. */
    private boolean calledFor() {
        return level.isLoaded(heart) && level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm && storm.calling() != null;
    }

    /** Tubes and jars never push, so whoever wants essentia has to draw it. */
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
            if (!level.isLoaded(heart) || level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm && storm.keep(worldPosition, gives(), runed())) {
                return null;
            }
            heart = null;
            setChanged();
        }
        String problem = "no_heart";
        for (EddyHeartBlockEntity storm : heartsInReach()) {
            String why = runed() && !storm.state().gyre() ? "needs_gyre" : !clearTo(storm.getBlockPos()) ? "obstructed"
                    : !storm.tie(worldPosition, gives(), runed()) ? "too_many" : null;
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
        List<EddyHeartBlockEntity> found = new ArrayList<>();
        for (BlockEntity entity : Nearby.blockEntities(level, worldPosition, Config.MOORING_REACH.get())) {
            if (entity instanceof EddyHeartBlockEntity storm) {
                found.add(storm);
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
        return Sightline.clear(level, worldPosition, storm);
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
        return EssentiaPull.of(wanted.aspect(level), Essentia.PULL);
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
