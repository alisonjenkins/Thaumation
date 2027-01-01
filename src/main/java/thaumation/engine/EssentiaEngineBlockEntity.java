package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaTransferFeedback;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaItemStorage;
import com.leclowndu93150.thaumaturge.api.essentia.ItemEssentiaTransferResult;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneCraftingTransaction;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneWorkbenchContext;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneRecipe;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneWorkbench;
import com.leclowndu93150.thaumaturge.api.transaction.SnapshotJournal;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import com.leclowndu93150.thaumaturge.api.transaction.TransactionContext;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.block.EssentiaEngineBlock;
import thaumation.essentia.Essentia;

/** Holds one essentia and a shown recipe. Ingredients stay in their cells until the finished item takes their place. */
public final class EssentiaEngineBlockEntity extends BlockEntity {
    public static final int SIDE = 3;
    public static final int CELLS = SIDE * SIDE;
    public static final int CRYSTALS = 6;
    public static final int MOST_KEPT = CELLS * 64;

    /** Thaumaturge asks a quarter more vis when crystals are used. Only a guide for the Governor: it sets the price itself. */
    private static final float CRYSTAL_SURCHARGE = 1.25F;
    private static final int BEAT_TICKS = 10;
    private static final int WHOLE_TICKS = 100;
    private static final int HUM_TICKS = 80;
    private static final int SHOW_TICKS = 4;

    final SimpleContainer pattern = new Cells(CELLS);
    final SimpleContainer cells = new Cells(CELLS);
    final SimpleContainer crystals = new Cells(CRYSTALS);
    final SimpleContainer results = new Cells(CELLS);
    private final IItemHandler handler = new EngineHandler(this);
    private final Contents contents = new Contents();

    @Nullable
    private AspectInstance held;
    @Nullable
    private UUID owner;
    /** The recipe that the owner was last seen to know, which still counts while the owner is away. */
    @Nullable
    private ResourceLocation known;
    private int keep = 1;
    private int progress;
    private boolean resting;
    private EngineState state = EngineState.EMPTY;
    private int done;

    @Nullable
    private RecipeHolder<?> shown;
    private ItemStack shownResult = ItemStack.EMPTY;
    private boolean read;
    private boolean touched = true;
    private boolean changed;

    public EssentiaEngineBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.ESSENTIA_ENGINE_ENTITY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EssentiaEngineBlockEntity engine) {
        long time = level.getGameTime() + pos.hashCode();
        if (Math.floorMod(time, WHOLE_TICKS) == 0 && !EssentiaEngineBlock.whole(level, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        boolean beat = Math.floorMod(time, BEAT_TICKS) == 0;
        if (beat && engine.room() > 0) {
            for (int part = 0; part < EssentiaEngineBlock.PARTS; part++) {
                Essentia.draw(level, EssentiaEngineBlock.part(pos, part), new EngineSocket(engine, part), engine::drinks);
            }
        }
        engine.work((ServerLevel) level, beat);
        if (engine.state == EngineState.WRONG_ESSENTIA && Math.floorMod(time, HUM_TICKS) == 0) {
            engine.sound(SoundEvents.BEACON_AMBIENT, 0.3F, 0.7F);
        }
        if (engine.changed && Math.floorMod(time, SHOW_TICKS) == 0) {
            engine.changed = false;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition.getX() + 1, worldPosition.getY() + 1.5, worldPosition.getZ() + 1, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void work(ServerLevel level, boolean beat) {
        if (beat || touched) {
            touched = false;
            EngineState before = blocked(level);
            if (before == null && progress == 0) {
                before = Governor.rest(level, worldPosition, resting, visNeeded());
                resting = before != null;
            }
            become(before);
        }
        if (state != EngineState.WORKING || ++progress < Config.ENGINE_TICKS.get()) {
            return;
        }
        EngineState problem = finish(level);
        touched = problem == null;
        if (problem == null) {
            progress = 0;
            done++;
            changed = true;
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F, 0.8F);
            AuraHelper.addFlux(level, worldPosition, Config.ENGINE_STRAIN.get().floatValue());
        } else {
            resting = problem.resting();
            become(problem);
        }
        setChanged();
    }

    private void become(@Nullable EngineState problem) {
        EngineState now = problem == null ? EngineState.WORKING : problem;
        // Work that is done and only waits for room is not thrown away.
        if (now != EngineState.WORKING && now != EngineState.FULL) {
            progress = 0;
        }
        if (now != state) {
            state = now;
            changed = true;
            setChanged();
        }
    }

    /** What keeps the Engine from working, apart from the air; null if nothing does. */
    @Nullable
    private EngineState blocked(ServerLevel level) {
        if (held != null && !held.aspect().is(TTAspects.FABRICO)) {
            return EngineState.WRONG_ESSENTIA;
        }
        if (amount() < Math.max(1, Config.ENGINE_COST.get())) {
            return EngineState.EMPTY;
        }
        readPattern(level);
        if (shown == null) {
            return EngineState.NO_RECIPE;
        }
        if (special(shown)) {
            return EngineState.SPECIAL_RECIPE;
        }
        if (shown.value() instanceof IArcaneRecipe arcane) {
            EngineState unknown = unknown(level, arcane);
            if (unknown != null) {
                return unknown;
            }
        }
        if (results.countItem(shownResult.getItem()) >= keep) {
            return EngineState.ENOUGH;
        }
        CraftingInput input = lay(cells.getItems()).input();
        if (!matches(shown, input, level)) {
            return EngineState.INGREDIENTS;
        }
        if (shown.value() instanceof IArcaneRecipe arcane) {
            AspectList have = crystalsHeld();
            for (AspectInstance cost : arcane.crystalCost().entries()) {
                if (have.amountOf(cost.aspect()) < cost.amount()) {
                    return EngineState.CRYSTALS;
                }
            }
        }
        SimpleContainer room = new SimpleContainer(CELLS);
        for (int i = 0; i < CELLS; i++) {
            room.setItem(i, results.getItem(i).copy());
        }
        return place(room, shownResult.copy(), leftovers(shown, input)) ? null : EngineState.FULL;
    }

    /** Whether the owner lacks the research, or null if the owner has it. */
    @Nullable
    private EngineState unknown(ServerLevel level, IArcaneRecipe recipe) {
        if (recipe.researchGate().isEmpty()) {
            return null;
        }
        ServerPlayer present = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (present == null) {
            return shown.id().equals(known) ? null : EngineState.OWNER_AWAY;
        }
        boolean knows = recipe.doesPassGate(present);
        ResourceLocation now = knows ? shown.id() : null;
        if (!Objects.equals(now, known)) {
            known = now;
            setChanged();
        }
        return knows ? null : EngineState.RESEARCH;
    }

    /** The most vis that the next piece of work can take from the aura. */
    private int visNeeded() {
        return shown != null && shown.value() instanceof IArcaneRecipe arcane && arcane.visCost() > 0
                ? Mth.ceil(arcane.visCost() * (arcane.crystalCost().isEmpty() ? 1 : CRYSTAL_SURCHARGE)) : 0;
    }

    /** Swaps payment and ingredients for the finished item, all at once or not at all. */
    @Nullable
    private EngineState finish(ServerLevel level) {
        try (Transaction all = Transaction.openRoot()) {
            contents.updateSnapshots(all);
            CraftingInput.Positioned laid = lay(cells.getItems());
            ItemStack result;
            List<ItemStack> leftovers;
            if (shown.value() instanceof IArcaneRecipe arcane) {
                ServerPlayer hand = EngineOwner.standIn(level, owner == null ? host() : owner, arcane);
                ArcaneWorkbenchContext context = ArcaneWorkbenchContext.placed(hand, worldPosition, host(), owner);
                EngineGrid grid = new EngineGrid(laid.input(), crystalsHeld());
                ArcaneCraftingTransaction.Inspection found = ArcaneCraftingTransaction.inspect(context, hand, grid);
                if (found.recipeId() == null || !found.recipeId().location().equals(shown.id())) {
                    return EngineState.NO_RECIPE;
                }
                ArcaneCraftingTransaction.Result made = ArcaneCraftingTransaction.craft(context, hand, grid,
                        (used, inner) -> use(laid, used.crystals()), all);
                if (!made.successful()) {
                    return switch (made.failure()) {
                        case PAYMENT_UNAVAILABLE -> EngineState.VIS;
                        case RESEARCH_LOCKED -> EngineState.RESEARCH;
                        default -> EngineState.INGREDIENTS;
                    };
                }
                result = made.output();
                leftovers = made.remainders();
            } else {
                CraftingRecipe recipe = (CraftingRecipe) shown.value();
                result = recipe.assemble(laid.input(), level.registryAccess());
                leftovers = recipe.getRemainingItems(laid.input());
                use(laid, AspectList.EMPTY);
            }
            if (result.isEmpty()) {
                return EngineState.NO_RECIPE;
            }
            if (!place(results, result.copy(), leftovers)) {
                return EngineState.FULL;
            }
            int rest = amount() - Config.ENGINE_COST.get();
            held = rest > 0 ? held.withAmount(rest) : null;
            all.commit();
            return null;
        }
    }

    private boolean use(CraftingInput.Positioned laid, AspectList crystalCost) {
        for (int y = 0; y < laid.input().height(); y++) {
            for (int x = 0; x < laid.input().width(); x++) {
                cells.removeItem(laid.left() + x + (laid.top() + y) * SIDE, 1);
            }
        }
        for (AspectInstance cost : crystalCost.entries()) {
            int due = cost.amount();
            for (int i = 0; i < CRYSTALS && due > 0; i++) {
                if (cost.aspect().equals(EssentiaCrystalAccess.aspect(crystals.getItem(i)))) {
                    due -= crystals.removeItem(i, due).getCount();
                }
            }
            if (due > 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean place(SimpleContainer into, ItemStack result, List<ItemStack> leftovers) {
        if (!into.addItem(result).isEmpty()) {
            return false;
        }
        for (ItemStack leftover : leftovers) {
            if (!into.addItem(leftover.copy()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** A recipe whose result depends on more than its pattern, such as dyeing. Every arcane recipe calls itself special. */
    private static boolean special(RecipeHolder<?> recipe) {
        return recipe.value().isSpecial() && !(recipe.value() instanceof IArcaneRecipe);
    }

    private static List<ItemStack> leftovers(RecipeHolder<?> recipe, CraftingInput input) {
        return recipe.value() instanceof IArcaneRecipe arcane
                ? arcane.getRemainingItems(new EngineGrid(input, arcane.crystalCost()))
                : ((CraftingRecipe) recipe.value()).getRemainingItems(input);
    }

    private static CraftingInput.Positioned lay(List<ItemStack> items) {
        return CraftingInput.ofPositioned(SIDE, SIDE, items);
    }

    private static boolean matches(RecipeHolder<?> recipe, CraftingInput input, Level level) {
        if (input.isEmpty()) {
            return false;
        }
        return recipe.value() instanceof IArcaneRecipe arcane
                ? arcane.matches(new EngineGrid(input, arcane.crystalCost()), level)
                : recipe.value() instanceof CraftingRecipe plain && plain.matches(input, level);
    }

    private AspectList crystalsHeld() {
        AspectList sum = AspectList.EMPTY;
        for (ItemStack stack : crystals.getItems()) {
            Holder<IAspect> aspect = EssentiaCrystalAccess.aspect(stack);
            if (aspect != null) {
                sum = sum.add(aspect, stack.getCount());
            }
        }
        return sum;
    }

    /** Finds the recipe again after the pattern or the recipes changed. */
    private void readPattern(Level level) {
        var recipes = level.getRecipeManager();
        if (read && (shown == null || recipes.byKey(shown.id()).orElse(null) == shown)) {
            return;
        }
        read = true;
        RecipeHolder<?> before = shown;
        shown = null;
        shownResult = ItemStack.EMPTY;
        CraftingInput input = lay(pattern.getItems()).input();
        if (!input.isEmpty()) {
            shown = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElse(null);
            if (shown == null) {
                shown = arcane(level, input);
            }
            if (shown != null) {
                shownResult = shown.value() instanceof IArcaneRecipe arcane
                        ? arcane.assemble(new EngineGrid(input, arcane.crystalCost()), level.registryAccess())
                        : ((CraftingRecipe) shown.value()).assemble(input, level.registryAccess());
                shown = shownResult.isEmpty() ? null : shown;
            }
        }
        changed |= before != shown;
    }

    /** The arcane recipe laid out here, if possible one that the owner knows. */
    @Nullable
    private RecipeHolder<?> arcane(Level level, CraftingInput input) {
        ServerPlayer present = owner == null || level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        RecipeHolder<?> first = null;
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            if (holder.value() instanceof IArcaneRecipe arcane && matches(holder, input, level)) {
                if (holder.id().equals(known) || present != null && arcane.doesPassGate(present)) {
                    return holder;
                }
                first = first == null ? holder : first;
            }
        }
        return first;
    }

    /** Whether this item, laid in this cell beside what is there already, still makes the shown recipe. */
    boolean fits(int cell, ItemStack stack) {
        if (level == null || stack.isEmpty() || pattern.getItem(cell).isEmpty()) {
            return false;
        }
        readPattern(level);
        if (shown == null || special(shown)) {
            return false;
        }
        List<ItemStack> laid = new ArrayList<>(CELLS);
        for (int i = 0; i < CELLS; i++) {
            ItemStack there = cells.getItem(i);
            laid.add(i == cell ? stack.copyWithCount(1) : there.isEmpty() ? pattern.getItem(i) : there);
        }
        return matches(shown, lay(laid).input(), level);
    }

    /** How many of this crystal one piece of work takes. */
    int crystalCost(ItemStack stack) {
        if (level == null || !EssentiaCrystalAccess.isConfigured(stack)) {
            return 0;
        }
        readPattern(level);
        Holder<IAspect> aspect = EssentiaCrystalAccess.aspect(stack);
        return shown != null && shown.value() instanceof IArcaneRecipe arcane
                && ItemStack.isSameItemSameComponents(stack, EssentiaCrystalAccess.create(aspect, 1)) ? arcane.crystalCost().amountOf(aspect) : 0;
    }

    boolean takes(ItemStack stack) {
        return insert(stack.copyWithCount(1), true).isEmpty();
    }

    /**
     * Shares the stack out, always to where the fewest pieces of work are laid out, so that ingredients for one
     * are never stuck in a single cell. Returns what does not fit.
     */
    ItemStack insert(ItemStack stack, boolean simulate) {
        int crystalCost = crystalCost(stack);
        int crystalSlot = crystalCost > 0 ? crystalSlot(stack) : -1;
        int[] counts = new int[CELLS + 1];
        int[] each = new int[CELLS + 1];
        for (int i = 0; i < CELLS; i++) {
            ItemStack there = cells.getItem(i);
            counts[i] = there.getCount();
            each[i] = (there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack)) && fits(i, stack) ? 1 : 0;
        }
        if (crystalSlot >= 0) {
            counts[CELLS] = crystals.getItem(crystalSlot).getCount();
            each[CELLS] = crystalCost;
        }
        int left = stack.getCount();
        int most = stack.getMaxStackSize();
        while (left > 0) {
            int best = -1;
            for (int i = 0; i <= CELLS; i++) {
                if (each[i] > 0 && counts[i] < most && (best < 0 || counts[i] * each[best] < counts[best] * each[i])) {
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            counts[best]++;
            left--;
        }
        if (!simulate && left < stack.getCount()) {
            for (int i = 0; i < CELLS; i++) {
                if (each[i] > 0 && counts[i] != cells.getItem(i).getCount()) {
                    cells.setItem(i, stack.copyWithCount(counts[i]));
                }
            }
            if (crystalSlot >= 0 && counts[CELLS] != crystals.getItem(crystalSlot).getCount()) {
                crystals.setItem(crystalSlot, stack.copyWithCount(counts[CELLS]));
            }
        }
        return left == 0 ? ItemStack.EMPTY : stack.copyWithCount(left);
    }

    private int crystalSlot(ItemStack stack) {
        int empty = -1;
        for (int i = 0; i < CRYSTALS; i++) {
            if (ItemStack.isSameItemSameComponents(crystals.getItem(i), stack)) {
                return i;
            }
            empty = empty < 0 && crystals.getItem(i).isEmpty() ? i : empty;
        }
        return empty;
    }

    /** Shows the Engine one item of a recipe. Ingredients laid out for the recipe before go back to the player. */
    void show(int cell, ItemStack example, Player player) {
        ItemStack now = example.copyWithCount(example.isEmpty() ? 0 : 1);
        if (ItemStack.isSameItemSameComponents(now, pattern.getItem(cell))) {
            return;
        }
        pattern.setItem(cell, now);
        read = false;
        progress = 0;
        for (SimpleContainer laid : List.of(cells, crystals)) {
            for (int i = 0; i < laid.getContainerSize(); i++) {
                ItemStack back = laid.removeItemNoUpdate(i);
                if (!back.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(back);
                }
            }
        }
        readPattern(level);
        touch();
    }

    void keep(int amount) {
        keep = Mth.clamp(amount, 1, MOST_KEPT);
        touch();
    }

    /** The first to put it up or use it is its owner. */
    public void claim(Player player) {
        if (owner == null) {
            owner = player.getUUID();
            touch();
        }
    }

    public static boolean pours(ItemStack stack) {
        return Essentia.vessel(stack.copyWithCount(1)) != null;
    }

    /** Pours a phial or jar in, or fills an empty one. Returns what to tell the player. */
    public Component pour(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ItemStack one = stack.copyWithCount(1);
        IEssentiaItemStorage vessel = Essentia.vessel(one);
        if (vessel.contents().totalAmount() > 0) {
            for (AspectInstance offered : vessel.contents().entries()) {
                if (drinks(offered.aspect()) && room() > 0) {
                    ItemEssentiaTransferResult poured = vessel.extract(offered.aspect(), Math.min(offered.amount(), room()));
                    if (poured.amountMoved() > 0) {
                        drink(offered.aspect(), poured.amountMoved(), false);
                        Essentia.replaceOne(player, hand, stack, poured.resultingStack());
                        EssentiaTransferFeedback.playDrain(player, poured.resultingStack(), poured.amountMoved());
                        return holds();
                    }
                }
            }
            return Component.translatable("message.thaumation.engine." + (held != null && room() > 0 ? "other_essentia" : "filled"));
        }
        if (held != null && vessel.canInsert(held.aspect())) {
            ItemEssentiaTransferResult filled = vessel.insert(held.aspect(), Math.min(held.amount(), vessel.capacity(held.aspect())));
            if (filled.amountMoved() > 0) {
                int rest = held.amount() - filled.amountMoved();
                held = rest > 0 ? held.withAmount(rest) : null;
                touch();
                Essentia.replaceOne(player, hand, stack, filled.resultingStack());
                EssentiaTransferFeedback.playFill(player, filled.resultingStack(), filled.amountMoved());
            }
        }
        return holds();
    }

    private Component holds() {
        return Component.translatable("message.thaumation.engine.holds", amount(), Config.ENGINE_ESSENTIA.get());
    }

    /** Lets the essentia run out into the air, where it becomes flux. */
    public Component spill() {
        if (held == null) {
            return EngineState.EMPTY.message();
        }
        AuraHelper.polluteAura(level, worldPosition, (float) (held.amount() * Config.ENGINE_SPILL.get()), true);
        held = null;
        touch();
        return Component.translatable("message.thaumation.engine.spilled");
    }

    /** Drops every item and spills the essentia, as the block is going away. */
    public void letGo() {
        for (SimpleContainer all : List.of(cells, crystals, results)) {
            Containers.dropContents(level, worldPosition, all);
            all.clearContent();
        }
        if (held != null) {
            spill();
        }
    }

    @Nullable
    public Holder<IAspect> aspect() {
        return held == null ? null : held.aspect();
    }

    public int amount() {
        return held == null ? 0 : held.amount();
    }

    int room() {
        return Math.max(0, Config.ENGINE_ESSENTIA.get() - amount());
    }

    private boolean drinks(Holder<IAspect> aspect) {
        return held == null || held.aspect().equals(aspect);
    }

    int drink(Holder<IAspect> aspect, int amount, boolean simulate) {
        int taken = amount > 0 && drinks(aspect) ? Math.min(amount, room()) : 0;
        if (!simulate && taken > 0) {
            held = new AspectInstance(aspect, amount() + taken);
            touch();
        }
        return taken;
    }

    int progress() {
        return progress;
    }

    public EngineState state() {
        return state;
    }

    public int kept() {
        return keep;
    }

    /** Goes up by one with each finished piece of work. */
    public int done() {
        return done;
    }

    public ItemStack result() {
        return shownResult;
    }

    public List<ItemStack> shownItems() {
        return pattern.getItems();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public IItemHandler handler() {
        return handler;
    }

    /** Names this Engine to Thaumaturge, and to our own aura source. */
    UUID host() {
        return UUID.nameUUIDFromBytes(("thaumation:engine:" + level.dimension().location() + worldPosition.asLong()).getBytes(StandardCharsets.UTF_8));
    }

    /** Pays for arcane work at an Engine out of the aura around it. */
    public static int supplyVis(ArcaneWorkbenchContext context, ServerPlayer player, IArcaneWorkbench workbench, int need, TransactionContext transaction) {
        BlockPos pos = context.position();
        if (pos == null || !(context.level().getBlockEntity(pos) instanceof EssentiaEngineBlockEntity engine)
                || !engine.host().equals(context.hostIdentity()) || AuraHelper.getVis(context.level(), pos) < need) {
            return 0;
        }
        return Mth.floor(AuraHelper.drainVis(context.level(), pos, need, transaction) + 1.0e-3F);
    }

    private void touch() {
        touched = true;
        changed = true;
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        forgetSockets();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        forgetSockets();
    }

    /** Neighbours of the other parts may still hold on to an Engine that was not there, or is no more. */
    private void forgetSockets() {
        if (level != null && !level.isClientSide) {
            for (int part = 0; part < EssentiaEngineBlock.PARTS; part++) {
                level.invalidateCapabilities(EssentiaEngineBlock.part(worldPosition, part));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShown(tag, registries);
        save(tag, "cells", cells, registries);
        save(tag, "crystals", crystals, registries);
        save(tag, "results", results, registries);
        tag.putInt("progress", progress);
        tag.putBoolean("resting", resting);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        if (known != null) {
            tag.putString("known", known.toString());
        }
    }

    private void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        if (held != null) {
            tag.put("held", AspectInstance.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), held).getOrThrow());
        }
        save(tag, "pattern", pattern, registries);
        tag.putInt("keep", keep);
        tag.putInt("state", state.ordinal());
        tag.putInt("done", done);
    }

    private static void save(CompoundTag tag, String name, SimpleContainer items, HolderLookup.Provider registries) {
        tag.put(name, ContainerHelper.saveAllItems(new CompoundTag(), items.getItems(), registries));
    }

    private static void load(CompoundTag tag, String name, SimpleContainer items, HolderLookup.Provider registries) {
        if (!tag.contains(name)) {
            return;
        }
        NonNullList<ItemStack> read = NonNullList.withSize(items.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag.getCompound(name), read, registries);
        for (int i = 0; i < read.size(); i++) {
            items.setItem(i, read.get(i));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = tag.contains("held")
                ? AspectInstance.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("held")).result().orElse(null) : null;
        load(tag, "pattern", pattern, registries);
        load(tag, "cells", cells, registries);
        load(tag, "crystals", crystals, registries);
        load(tag, "results", results, registries);
        keep = Mth.clamp(tag.getInt("keep"), 1, MOST_KEPT);
        progress = tag.getInt("progress");
        resting = tag.getBoolean("resting");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        known = tag.contains("known") ? ResourceLocation.tryParse(tag.getString("known")) : null;
        state = EngineState.of(tag.getInt("state"));
        done = tag.getInt("done");
        shownResult = ItemStack.parseOptional(registries, tag.getCompound("result"));
        read = false;
        touched = true;
    }

    /** What others can see of it. What lies inside is for the screen alone. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShown(tag, registries);
        tag.put("result", shownResult.saveOptional(registries));
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private final class Cells extends SimpleContainer {
        Cells(int size) {
            super(size);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            touched = true;
            EssentiaEngineBlockEntity.this.setChanged();
        }
    }

    private record Before(List<List<ItemStack>> items, @Nullable AspectInstance held) {
    }

    private final class Contents extends SnapshotJournal<Before> {
        private final List<SimpleContainer> all = List.of(cells, crystals, results);

        @Override
        protected Before createSnapshot() {
            return new Before(all.stream().map(c -> c.getItems().stream().map(ItemStack::copy).toList()).toList(), held);
        }

        @Override
        protected void revertToSnapshot(Before before) {
            for (int c = 0; c < all.size(); c++) {
                for (int i = 0; i < before.items().get(c).size(); i++) {
                    all.get(c).setItem(i, before.items().get(c).get(i));
                }
            }
            held = before.held();
        }
    }
}
