package thaumation.oven;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.items.IGogglesReadout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.block.OvenBlock;
import thaumation.block.OvenPartBlock;
import thaumation.engine.Governor;
import thaumation.making.Craft;
import thaumation.storage.ItemKey;
import thaumation.stream.Maker;

/** Bakes the dish on its sill out of what comes down its chimney. */
public final class OvenBlockEntity extends BlockEntity implements IGogglesReadout, Maker {
    private static final int BEAT_TICKS = 10;
    private static final int SHOW_TICKS = 4;
    private static final int WHOLE_TICKS = 20;
    private static final float WARM = 0.4F;
    private static final float HEATS = 0.025F;
    private static final float COOLS = 0.01F;
    private static final int SMOKE_EVERY = 3;
    private static final int CRACKLE_EVERY = 50;
    private static final int PUFF = 7;
    private static final double CHIMNEY_TOP = 1.95;
    private static final Vec3 ABOVE = new Vec3(0.5, 2.6, 0.5);

    private final NonNullList<ItemStack> inside = NonNullList.withSize(Dish.PLACES, ItemStack.EMPTY);
    private final IItemHandler chimney = new ChimneyHandler(this);
    /** Finished, or no longer wanted, and not out of the mouth yet. */
    private List<ItemStack> leaving = List.of();
    private ItemStack dish = ItemStack.EMPTY;
    /** Which way to bake the dish was asked for. */
    @Nullable
    private ResourceLocation chosen;
    /** What the fire was before it woke. */
    private BlockState hearth = Blocks.CAMPFIRE.defaultBlockState();
    private boolean whole;
    private OvenState state = OvenState.WAKING;
    private int progress;
    /** The batch under way has had its vis. */
    private boolean paid;
    private boolean resting;
    private int batches;

    /** How much the fire glows, from 0 to 1, now and a tick ago. Only seen, and only kept by who sees it. */
    private float heat;
    private float cooler;
    private int seen = -1;

    private List<Dish> ways = List.of();
    @Nullable
    private Dish way;
    @Nullable
    private RecipeManager read;
    private boolean touched = true;
    private boolean changed;

    public OvenBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.OVEN_ENTITY.get(), pos, state);
    }

    @Nullable
    public static IItemHandler chimneyAt(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity entity, @Nullable Direction side) {
        OvenBlockEntity oven = OvenPartBlock.below(level, pos, state, side);
        return oven == null ? null : oven.chimney;
    }

    // ---- its 27 blocks ----

    public void remember(BlockState before) {
        hearth = before;
        setChanged();
    }

    public Direction front() {
        return OvenBlock.front(getBlockState());
    }

    private Mouth mouth() {
        return new Mouth(level, worldPosition, front());
    }

    /**
     * Tells new parts where they stand. Salis Mundus changes one block after the other, perhaps with a chunk unloaded
     * in between, so a block that is still what it was only makes this wait.
     */
    private boolean gather() {
        boolean waits = false;
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            BlockPos pos = Cell.from(worldPosition, cell);
            if (cell == Cell.FIRE) {
                continue;
            }
            if (!level.isLoaded(pos)) {
                waits = true;
                continue;
            }
            BlockState there = level.getBlockState(pos);
            if (!isPart(there, cell)) {
                if (whole || !there.is(Was.at(cell, front()).block)) {
                    comeApart();
                    return false;
                }
                waits = true;
            }
        }
        if (!whole && !waits) {
            for (int cell = 0; cell < Cell.COUNT; cell++) {
                if (cell != Cell.FIRE) {
                    BlockPos pos = Cell.from(worldPosition, cell);
                    level.setBlock(pos, level.getBlockState(pos).setValue(OvenPartBlock.CELL, cell), Block.UPDATE_ALL);
                }
            }
            whole = true;
            level.invalidateCapabilities(Cell.from(worldPosition, Cell.CHIMNEY));
            touch();
        }
        return whole;
    }

    private static boolean isPart(BlockState state, int cell) {
        if (!state.is(Thaumation.OVEN_PART.get())) {
            return false;
        }
        int told = state.getValue(OvenPartBlock.CELL);
        return told == cell || told == Cell.FIRE;
    }

    public void comeApart() {
        level.setBlock(worldPosition, hearth, Block.UPDATE_ALL);
    }

    /** Makes of every part that still stands what it was. */
    public static void turnBack(Level level, BlockPos fire) {
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            BlockPos pos = Cell.from(fire, cell);
            if (cell != Cell.FIRE && level.isLoaded(pos) && isPart(level.getBlockState(pos), cell)) {
                level.setBlock(pos, level.getBlockState(pos).getValue(OvenPartBlock.WAS).block.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos chimney = Cell.from(fire, Cell.CHIMNEY);
        if (level.isLoaded(chimney)) {
            BlockState wall = level.getBlockState(chimney);
            Block.updateOrDestroy(wall, Block.updateFromNeighbourShapes(wall, level, chimney), level, chimney, Block.UPDATE_ALL);
        }
    }

    /** Drops everything before the mouth, as the blocks around the fire are about to be whole again. */
    public void letGo() {
        List<ItemStack> all = new ArrayList<>(leaving);
        all.addAll(inside);
        all.add(dish);
        leaving = List.of();
        inside.clear();
        dish = ItemStack.EMPTY;
        Mouth mouth = mouth();
        all.stream().filter(stack -> !stack.isEmpty()).forEach(mouth::drop);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        forgetChimney();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        forgetChimney();
    }

    /** What stands on it may still hold on to an Oven that was not there, or is no more. */
    private void forgetChimney() {
        if (level != null && !level.isClientSide) {
            level.invalidateCapabilities(Cell.from(worldPosition, Cell.CHIMNEY));
        }
    }

    // ---- baking ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, OvenBlockEntity oven) {
        long time = level.getGameTime() + pos.hashCode();
        if ((!oven.whole || Math.floorMod(time, WHOLE_TICKS) == 0) && !oven.gather()) {
            return;
        }
        boolean beat = Math.floorMod(time, BEAT_TICKS) == 0;
        if (!oven.leaving.isEmpty() && (beat || oven.touched)) {
            oven.leaving = oven.mouth().send(oven.leaving);
            oven.setChanged();
        }
        if (oven.progress > 0) {
            oven.bake(beat);
        } else if (beat || oven.touched) {
            oven.touched = false;
            oven.begin();
        }
        if (oven.changed && Math.floorMod(time, SHOW_TICKS) == 0) {
            oven.changed = false;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private void begin() {
        OvenState problem = blocked();
        if (problem != null) {
            become(problem);
            return;
        }
        float cost = Config.OVEN_VIS.get().floatValue();
        float vis = AuraHelper.getVis(level, worldPosition);
        if (!paid && vis >= cost && vis > AuraHelper.getAuraBase(level, worldPosition) * Config.OVEN_VIS_STOP.get()) {
            AuraHelper.drainVis(level, worldPosition, cost, false);
            paid = true;
        }
        progress = 1;
        become(paid ? OvenState.BAKING : OvenState.SLOW);
    }

    /** What keeps the next batch from starting; null if nothing does. */
    @Nullable
    private OvenState blocked() {
        if (dish.isEmpty()) {
            return OvenState.NO_DISH;
        }
        Dish now = way();
        if (now == null) {
            return OvenState.NO_RECIPE;
        }
        if (now.bake(level, inside).isEmpty()) {
            return OvenState.INGREDIENTS;
        }
        if (signalled()) {
            return OvenState.SIGNAL;
        }
        resting = Governor.foul(level, worldPosition, resting);
        if (resting) {
            return OvenState.FLUX;
        }
        return leaving.isEmpty() && mouth().takes(batch(now)) ? null : OvenState.FULL;
    }

    private boolean signalled() {
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            if (level.hasNeighborSignal(Cell.from(worldPosition, cell))) {
                return true;
            }
        }
        return false;
    }

    private List<ItemStack> batch(Dish now) {
        List<ItemStack> batch = new ArrayList<>();
        batch.add(now.bake(level, inside));
        batch.addAll(now.leftovers(inside));
        return batch;
    }

    private void bake(boolean beat) {
        if (progress < ticks()) {
            progress++;
            return;
        }
        if (!beat && state == OvenState.FULL) {
            return;
        }
        Dish now = way();
        List<ItemStack> batch = now == null ? List.of(ItemStack.EMPTY) : batch(now);
        if (batch.getFirst().isEmpty()) {
            progress = 0;
            touch();
            return;
        }
        if (!leaving.isEmpty() || !mouth().takes(batch)) {
            become(OvenState.FULL);
            return;
        }
        inside.forEach(stack -> stack.shrink(1));
        progress = 0;
        paid = false;
        leaving = mouth().send(batch);
        batches++;
        if (batches % Config.OVEN_FLUX_EVERY.get() == 0) {
            AuraHelper.polluteAura(level, worldPosition, 1, true);
        }
        sound(SoundEvents.DECORATED_POT_HIT, 0.7F, 0.7F);
        touch();
    }

    /** How long this batch takes from first to last. */
    private int ticks() {
        int ticks = (paid ? Config.OVEN_TICKS : Config.OVEN_SLOW_TICKS).get();
        List<? extends Integer> saved = Config.OVEN_BELLOWS.get();
        int blowing = Math.min(Bellows.count(level, worldPosition, front()), saved.size());
        for (int i = 0; i < blowing; i++) {
            ticks -= saved.get(i);
        }
        return Math.max(2, ticks);
    }

    private void become(OvenState now) {
        if (now != state) {
            state = now;
            changed = true;
            setChanged();
            level.setBlock(worldPosition, getBlockState().setValue(OvenBlock.LIT, now.baking()), Block.UPDATE_ALL);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void touch() {
        touched = true;
        changed = true;
        setChanged();
    }

    // ---- the dish on the sill ----

    /** Null if there is no dish, or no way to bake it. */
    @Nullable
    Dish way() {
        RecipeManager recipes = level.getRecipeManager();
        // A server reads its recipes into a new manager, and a client into the one that it has.
        boolean old = read != recipes || way != null && recipes.byKey(way.recipe().id()).orElse(null) != way.recipe();
        if (old && !dish.isEmpty()) {
            ways = Dish.waysTo(level, dish);
            way = ways.stream().filter(one -> one.recipe().id().equals(chosen)).findFirst().orElse(ways.isEmpty() ? null : ways.getFirst());
        }
        read = recipes;
        return way;
    }

    private void forgetWays() {
        read = null;
        way = null;
        ways = List.of();
    }

    private void setDish(ItemStack now) {
        dish = now;
        chosen = null;
        forgetWays();
        sortOut();
    }

    /** After a change of dish: what it still needs is laid out anew, and the rest leaves. */
    private void sortOut() {
        List<ItemStack> held = inside.stream().filter(stack -> !stack.isEmpty()).toList();
        inside.clear();
        List<ItemStack> out = new ArrayList<>(leaving);
        for (ItemStack stack : held) {
            ItemStack rest = insert(stack, false);
            if (!rest.isEmpty()) {
                out.add(rest);
            }
        }
        leaving = List.copyOf(out);
        progress = 0;
        touch();
    }

    /** Whether the one who uses it has a use for it here. What the dish needs comes before another dish. */
    public boolean use(Player player, InteractionHand hand, int cell) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack rest = insert(held, true);
        if (rest.getCount() < held.getCount()) {
            if (!level.isClientSide) {
                insert(held.copy(), false);
                player.setItemInHand(hand, player.hasInfiniteMaterials() ? held : rest);
                sound(SoundEvents.DECORATED_POT_INSERT, 0.6F, 1);
            }
            return true;
        }
        if (!Cell.inFront(cell, front()) || !dish.isEmpty() || !Dish.known(held)) {
            return false;
        }
        if (!level.isClientSide) {
            setDish(held.copyWithCount(1));
            held.consume(1, player);
            sound(SoundEvents.DECORATED_POT_INSERT, 0.6F, 0.8F);
            player.displayClientMessage(way() == null ? OvenState.NO_RECIPE.message() : howTo(), true);
        }
        return true;
    }

    /** With an empty hand: takes the dish back, or asks for another way to bake it. Elsewhere it only tells how things stand. */
    public void touch(Player player, int cell) {
        if (level.isClientSide) {
            return;
        }
        if (!Cell.inFront(cell, front()) || dish.isEmpty()) {
            player.displayClientMessage(state.message(), true);
        } else if (!player.isSecondaryUseActive()) {
            ItemStack taken = dish;
            setDish(ItemStack.EMPTY);
            player.getInventory().placeItemBackInInventory(taken);
            sound(SoundEvents.DECORATED_POT_INSERT, 0.6F, 0.8F);
        } else if (way() == null || ways.size() < 2) {
            player.displayClientMessage(Component.translatable(way == null ? "message.thaumation.oven.no_recipe" : "message.thaumation.oven.one_way"), true);
        } else {
            way = ways.get((ways.indexOf(way) + 1) % ways.size());
            chosen = way.recipe().id();
            sortOut();
            player.displayClientMessage(howTo(), true);
        }
    }

    /** One line of what a batch takes. */
    private Component howTo() {
        return Component.translatable("message.thaumation.oven.takes", list(List.of()));
    }

    /** What a batch takes that is not in these places yet, as one line; null if that is nothing. */
    @Nullable
    private Component list(List<ItemStack> laid) {
        Map<Ingredient, Integer> needs = new LinkedHashMap<>();
        for (int place = 0; place < Dish.PLACES; place++) {
            Ingredient needed = way().places().get(place);
            if (!needed.isEmpty() && (laid.isEmpty() || laid.get(place).isEmpty())) {
                needs.merge(needed, 1, Integer::sum);
            }
        }
        Component line = null;
        for (var need : needs.entrySet()) {
            ItemStack[] any = need.getKey().getItems();
            Component one = Component.translatable("message.thaumation.oven.of", need.getValue(), any.length == 0 ? "?" : any[0].getHoverName());
            line = line == null ? one : Component.translatable("message.thaumation.oven.and", line, one);
        }
        return line;
    }

    public ItemStack dish() {
        return dish;
    }

    public OvenState state() {
        return state;
    }

    /** Goes up by one with each finished batch. */
    public int batches() {
        return batches;
    }

    // ---- what is seen of it ----

    public static void clientTick(Level level, BlockPos pos, BlockState blockState, OvenBlockEntity oven) {
        float wanted = oven.state.baking() ? 1 : oven.dish.isEmpty() || oven.state == OvenState.WAKING ? 0 : WARM;
        oven.cooler = oven.heat;
        oven.heat += Mth.clamp(wanted - oven.heat, -COOLS, HEATS);
        RandomSource random = level.random;
        if (oven.state.baking()) {
            if (random.nextInt(SMOKE_EVERY) == 0) {
                oven.smoke(ParticleTypes.SMOKE, 0.02);
            }
            if (random.nextInt(CRACKLE_EVERY) == 0) {
                level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.4F + 0.3F * random.nextFloat(), 0.7F + 0.4F * random.nextFloat(), false);
            }
        }
        if (oven.seen >= 0 && oven.batches > oven.seen) {
            for (int i = 0; i < PUFF; i++) {
                oven.smoke(ParticleTypes.WHITE_SMOKE, 0.06);
            }
        }
        oven.seen = oven.batches;
    }

    private void smoke(ParticleOptions kind, double up) {
        RandomSource random = level.random;
        level.addParticle(kind, worldPosition.getX() + 0.35 + 0.3 * random.nextDouble(), worldPosition.getY() + CHIMNEY_TOP, worldPosition.getZ() + 0.35 + 0.3 * random.nextDouble(),
                0, up * (0.7 + 0.6 * random.nextDouble()), 0);
    }

    public float heat(float partialTick) {
        return Mth.lerp(partialTick, cooler, heat);
    }

    // ---- what lies inside ----

    public ItemStack inside(int place) {
        return inside.get(place);
    }

    boolean takes(ItemStack stack) {
        return insert(stack.copyWithCount(1), true).isEmpty();
    }

    /** Shares the stack out evenly over the places where it belongs. Returns what does not fit. */
    ItemStack insert(ItemStack stack, boolean simulate) {
        Dish now = stack.isEmpty() || level == null ? null : way();
        if (now == null) {
            return stack;
        }
        int[] counts = new int[Dish.PLACES];
        int left = stack.getCount();
        while (left > 0) {
            int best = -1;
            for (int place = 0; place < Dish.PLACES; place++) {
                ItemStack there = inside.get(place);
                int count = there.getCount() + counts[place];
                if (count < stack.getMaxStackSize() && (best < 0 || count < inside.get(best).getCount() + counts[best])
                        && now.belongs(place, stack) && (there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack))) {
                    best = place;
                }
            }
            if (best < 0) {
                break;
            }
            counts[best]++;
            left--;
        }
        if (!simulate && left < stack.getCount()) {
            for (int place = 0; place < Dish.PLACES; place++) {
                if (counts[place] > 0) {
                    inside.set(place, stack.copyWithCount(inside.get(place).getCount() + counts[place]));
                }
            }
            touch();
        }
        return left == 0 ? ItemStack.EMPTY : stack.copyWithCount(left);
    }

    /** What was thrown down the chimney and is not wanted hops out at the front. */
    public void catchThrown(ItemEntity item) {
        if (!whole) {
            return;
        }
        ItemStack rest = insert(item.getItem().copy(), false);
        if (rest.isEmpty()) {
            item.discard();
            return;
        }
        item.setItem(rest);
        mouth().hand(item);
    }

    // ---- what a Spout asks ----

    @Override
    public Object setting(ServerLevel level) {
        Dish now = way();
        return List.of(now == null ? "" : now.recipe().id(), level.getRecipeManager());
    }

    @Override
    public List<Craft<ItemKey, BlockPos>> crafts(ServerLevel level, BlockPos maker) {
        Dish now = way();
        Craft<ItemKey, BlockPos> craft = now == null ? null : now.craft(level);
        return craft == null ? List.of() : List.of(craft.by(maker));
    }

    /** Every kind has places of its own, each for a stack. */
    @Override
    public int mostInside(Craft<ItemKey, BlockPos> craft) {
        int most = craft.needs().stream().flatMap(need -> need.options().stream()).mapToInt(ItemKey::maxStackSize).min().orElse(1);
        return Math.max(1, Math.min(most, Config.MAKING_AHEAD.get()));
    }

    @Override
    public int recall(ItemStack kind, int most) {
        int got = 0;
        for (ItemStack there : inside) {
            if (got < most && ItemStack.isSameItemSameComponents(there, kind)) {
                int taken = Math.min(most - got, there.getCount());
                there.shrink(taken);
                got += taken;
            }
        }
        if (got > 0) {
            touch();
        }
        return got;
    }

    @Override
    public boolean working() {
        return state.baking();
    }

    @Override
    public Component tells() {
        return state.message();
    }

    @Override
    public Component teaches() {
        return Component.translatable("screen.thaumation.spout.learns_oven");
    }

    // ---- goggles ----

    @Override
    public List<Component> readout() {
        List<Component> lines = new ArrayList<>();
        lines.add(state.message());
        if (state == OvenState.INGREDIENTS && way() != null) {
            Component missing = list(inside);
            if (missing != null) {
                lines.add(missing);
            }
        }
        return lines;
    }

    @Override
    public Vec3 readoutAnchor() {
        return ABOVE;
    }

    // ---- keeping ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShown(tag, registries);
        ListTag out = new ListTag();
        leaving.forEach(stack -> out.add(stack.save(registries)));
        tag.put("leaving", out);
        tag.put("hearth", NbtUtils.writeBlockState(hearth));
        tag.putBoolean("whole", whole);
        tag.putInt("progress", progress);
        tag.putBoolean("paid", paid);
        tag.putBoolean("resting", resting);
    }

    private void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        ContainerHelper.saveAllItems(tag, inside, registries);
        tag.put("dish", dish.saveOptional(registries));
        if (chosen != null) {
            tag.putString("chosen", chosen.toString());
        }
        tag.putInt("state", state.ordinal());
        tag.putInt("batches", batches);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inside.clear();
        ContainerHelper.loadAllItems(tag, inside, registries);
        dish = ItemStack.parseOptional(registries, tag.getCompound("dish"));
        chosen = tag.contains("chosen") ? ResourceLocation.tryParse(tag.getString("chosen")) : null;
        state = OvenState.of(tag.getInt("state"));
        batches = tag.getInt("batches");
        leaving = tag.getList("leaving", Tag.TAG_COMPOUND).stream().map(stack -> ItemStack.parseOptional(registries, (CompoundTag) stack))
                .filter(stack -> !stack.isEmpty()).toList();
        if (tag.contains("hearth")) {
            hearth = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("hearth"));
        }
        whole = tag.getBoolean("whole");
        progress = tag.getInt("progress");
        paid = tag.getBoolean("paid");
        resting = tag.getBoolean("resting");
        forgetWays();
        touched = true;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShown(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
