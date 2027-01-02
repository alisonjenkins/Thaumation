package thaumation.stream;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import thaumation.Permission;
import thaumation.Thaumation;
import thaumation.block.EssentiaEngineBlock;
import thaumation.block.NameTag;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.storage.ItemKey;

public final class SpoutBlockEntity extends StreamNodeBlockEntity {
    /** The colour of waiting. */
    public static final int AMBER = 0xFFA21F;
    public static final int MAX_CHOICES = 9;
    public static final int MAX_AMOUNT = 9999;
    public static final int MAX_TAKES = 9;
    public static final int MAX_GIVES = 3;
    public static final int MAX_PORTION = 999;
    private static final int ASK_AGAIN_TICKS = 1200;
    private static final int HEED_TICKS = 20;
    private static final Wait[] WAITS = Wait.values();

    private final SpoutWork work = new SpoutWork(this);
    private final NameTag nameTag = new NameTag();
    @Nullable
    private Sigil sigil;
    private List<Choice> choices = List.of();
    private int amount = 64;
    private Wait wait = Wait.NOTHING;
    /** For the Sigil of Making: what goes in once, and what comes out of it. The first is what it is for. */
    private List<Portion> takes = List.of();
    private List<Portion> gives = List.of();
    /** How many of the first the storm shall always have. */
    private int stock;

    /** The Spout opens its target in the name of whoever last told it what to do. */
    @Nullable
    private UUID keeper;
    private boolean allowed;
    private String askedFor = "";
    private long askAgain;
    /** Programs change their minds faster than a Spout could work. */
    private long heedAgain;

    public SpoutBlockEntity(BlockPos pos, BlockState state) {
        super(Thaumation.SPOUT_ENTITY.get(), pos, state);
    }

    @Override
    public boolean isEnd() {
        return true;
    }

    SpoutWork work() {
        return work;
    }

    @Nullable
    public Sigil sigil() {
        return sigil;
    }

    public List<Choice> choices() {
        return choices;
    }

    /** How many a Spout with the Sigil of Keeping keeps. */
    public int amount() {
        return amount;
    }

    public List<Portion> takes() {
        return takes;
    }

    public List<Portion> gives() {
        return gives;
    }

    public int stock() {
        return stock;
    }

    /** Why it stands still, for the client too. */
    public Wait waitsFor() {
        return sigil == null ? Wait.NO_SIGIL : heart() == null ? Wait.UNJOINED : wait;
    }

    /** What it is called, if anybody has given it a name. */
    @Nullable
    public Component name() {
        return nameTag.name();
    }

    void name(Player player, ItemStack tag) {
        if (nameTag.hang(player, tag)) {
            sync();
        }
    }

    void dropName() {
        nameTag.drop(level, worldPosition);
    }

    /** Above the Sigil, which floats on one side. */
    @Override
    public Vec3 readoutAnchor() {
        return new Vec3(0, 0.65, 0);
    }

    /** From below: its word, what it waits for, what the storm says, and its name on top. */
    @Override
    public List<Component> readout() {
        List<Component> lines = new ArrayList<>();
        if (sigil != null) {
            lines.add(SigilItem.of(sigil).getDescription().copy().withColor(sigil.colour()));
        }
        Wait why = waitsFor();
        if (why != Wait.NOTHING) {
            lines.add(why.calls() ? why.message().copy().withColor(AMBER) : why.message());
        }
        lines.addAll(super.readout());
        if (name() != null) {
            lines.add(name());
        }
        return lines;
    }

    void setWait(Wait wait) {
        if (this.wait != wait) {
            this.wait = wait;
            sync();
        }
    }

    boolean names(ItemKey key, Streams streams) {
        for (Choice choice : choices) {
            if (choice.names(key, streams.traits(key).aspects())) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    Target target() {
        return Target.find(level, worldPosition, getBlockState().getValue(SpoutBlock.FACING));
    }

    /** The Engine that it stands at, for the client too. */
    @Nullable
    public EssentiaEngineBlockEntity engine() {
        BlockPos beside = worldPosition.relative(getBlockState().getValue(SpoutBlock.FACING));
        BlockState state = level.getBlockState(beside);
        return state.getBlock() instanceof EssentiaEngineBlock ? EssentiaEngineBlock.engine(level, beside, state) : null;
    }

    // ---- what a player tells it ----

    public void setSigil(ServerPlayer player, @Nullable Sigil sigil) {
        this.sigil = sigil;
        if (sigil == Sigil.KEEP) {
            choices = choices.stream().filter(choice -> choice.item() != null).limit(1).toList();
        }
        told(player);
    }

    public void setChoices(ServerPlayer player, List<Choice> choices) {
        this.choices = List.copyOf(choices);
        told(player);
    }

    public void setAmount(ServerPlayer player, int amount) {
        this.amount = Math.clamp(amount, 1, MAX_AMOUNT);
        told(player);
    }

    public void setMaking(ServerPlayer player, List<Portion> takes, List<Portion> gives, int stock) {
        this.takes = List.copyOf(takes);
        this.gives = List.copyOf(gives);
        this.stock = Math.clamp(stock, 0, MAX_AMOUNT);
        told(player);
    }

    @Nullable
    UUID keeper() {
        return keeper;
    }

    public boolean actsFor(UUID player) {
        return player.equals(keeper);
    }

    /**
     * What a program may tell it, which is to name other things to the Sigil that it has. It goes on acting for its keeper, with
     * the rights that it had. False if it was told something else only just before.
     */
    public boolean advise(List<Choice> choices, int amount) {
        if (choices.equals(this.choices) && amount == this.amount) {
            return true;
        }
        long now = level.getGameTime();
        if (now < heedAgain) {
            return false;
        }
        heedAgain = now + HEED_TICKS;
        this.choices = List.copyOf(choices);
        this.amount = Math.clamp(amount, 1, MAX_AMOUNT);
        work.settingsChanged();
        wait = Wait.NOTHING;
        Streams streams = streams();
        if (streams != null) {
            streams.wake(worldPosition);
        }
        sync();
        return true;
    }

    /** From now on it acts in the name of {@code player}. */
    void told(ServerPlayer player) {
        keeper = player.getUUID();
        work.settingsChanged();
        wait = Wait.NOTHING;
        Target target = target();
        if (target != null) {
            ask(player, target);
        }
        Streams streams = streams();
        askAgain = streams == null ? 0 : streams.clock() + ASK_AGAIN_TICKS;
        if (streams != null) {
            streams.wake();
        }
        sync();
    }

    /** Asks the keeper's rights now and then while they are here, and goes by the last answer while they are not. */
    boolean mayOpen(ServerLevel level, Target target, long clock) {
        boolean known = nameOf(target).equals(askedFor);
        if (known && !allowed) {
            return false;
        }
        if (!known || clock >= askAgain) {
            ServerPlayer player = keeper == null ? null : level.getServer().getPlayerList().getPlayer(keeper);
            if (player == null || player.level() != level) {
                return known;
            }
            askAgain = clock + ASK_AGAIN_TICKS + level.random.nextInt(ASK_AGAIN_TICKS / 10);
            ask(player, target);
        }
        return allowed;
    }

    private void ask(ServerPlayer player, Target target) {
        askedFor = nameOf(target);
        allowed = Permission.mayOpen(player, target.pos()) && (target.otherHalf() == null || Permission.mayOpen(player, target.otherHalf()));
        setChanged();
    }

    private static String nameOf(Target target) {
        return BuiltInRegistries.BLOCK.getKey(target.state().getBlock()) + "@" + target.pos().asLong();
    }

    // ---- saving ----

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sigil = Sigil.CODEC.byName(tag.getString("sigil"));
        List<Choice> loaded = new ArrayList<>();
        for (Tag choice : tag.getList("choices", Tag.TAG_COMPOUND)) {
            Choice.load((CompoundTag) choice, registries).ifPresent(loaded::add);
        }
        choices = List.copyOf(loaded);
        takes = portions(tag, "takes", registries);
        gives = portions(tag, "gives", registries);
        stock = tag.getInt("stock");
        amount = tag.contains("amount") ? tag.getInt("amount") : 64;
        wait = WAITS[Math.clamp(tag.getInt("wait"), 0, WAITS.length - 1)];
        keeper = tag.hasUUID("keeper") ? tag.getUUID("keeper") : null;
        allowed = tag.getBoolean("allowed");
        askedFor = tag.getString("asked_for");
        nameTag.load(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (sigil != null) {
            tag.putString("sigil", sigil.getSerializedName());
        }
        ListTag saved = new ListTag();
        choices.forEach(choice -> saved.add(choice.save(registries)));
        tag.put("choices", saved);
        save(tag, "takes", takes, registries);
        save(tag, "gives", gives, registries);
        if (stock > 0) {
            tag.putInt("stock", stock);
        }
        tag.putInt("amount", amount);
        tag.putBoolean("allowed", allowed);
        tag.putString("asked_for", askedFor);
        nameTag.save(tag, registries);
        if (keeper != null) {
            tag.putUUID("keeper", keeper);
        }
    }

    private static List<Portion> portions(CompoundTag tag, String name, HolderLookup.Provider registries) {
        List<Portion> loaded = new ArrayList<>();
        for (Tag portion : tag.getList(name, Tag.TAG_COMPOUND)) {
            Portion.load((CompoundTag) portion, registries).ifPresent(loaded::add);
        }
        return List.copyOf(loaded);
    }

    private static void save(CompoundTag tag, String name, List<Portion> portions, HolderLookup.Provider registries) {
        if (!portions.isEmpty()) {
            ListTag saved = new ListTag();
            portions.forEach(portion -> saved.add(portion.save(registries)));
            tag.put(name, saved);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("wait", wait.ordinal());
        tag.remove("keeper");
        return tag;
    }
}
