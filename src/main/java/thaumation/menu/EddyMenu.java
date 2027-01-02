package thaumation.menu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;
import thaumation.stream.Offers;

public final class EddyMenu extends SearchMenu {
    public static final int INVENTORY_Y = 138;
    private static final int KINDS_PER_PACKET = 64;

    @Nullable
    private final EddyHeartBlockEntity storm;
    private Vault.Limits limits = new Vault.Limits(0, 0);
    private long total;
    private int revision = -1;
    private final Map<Integer, ItemStack> offered = new LinkedHashMap<>();
    private int offeredRevision = -1;
    private final MakingView making = new MakingView(this);

    public EddyMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(Thaumation.EDDY_MENU.get(), containerId, inventory, INVENTORY_Y);
        storm = player.level().getBlockEntity(pos) instanceof EddyHeartBlockEntity found ? found : null;
    }

    public MakingView making() {
        return making;
    }

    @Nullable
    EddyHeartBlockEntity storm() {
        return storm;
    }

    @Override
    public Map<Integer, ItemStack> makeable() {
        return making.makeable();
    }

    @Override
    protected boolean ready() {
        return storm != null && storm.awake();
    }

    @Override
    protected ItemStack take(int id, int amount, boolean simulate) {
        if (simulate) {
            return storm.contents().extract(id, amount, true);
        }
        Vault<ItemKey> vault = storm.contents().vault();
        ItemKey key = vault.key(id);
        ItemStack taken = storm.extract(id, amount);
        if (key != null && taken.getCount() < Math.min(amount, key.maxStackSize()) && vault.promised(key) > 0) {
            player.displayClientMessage(Component.translatable("message.thaumation.eddy.promised", vault.promised(key)), true);
        }
        return taken;
    }

    @Override
    protected ItemStack store(ItemStack stack) {
        ItemStack rest = storm.insert(stack);
        if (!rest.isEmpty()) {
            player.displayClientMessage(storm.whyFull(rest), true);
        }
        return rest;
    }

    @Override
    protected void sendFor(int id, int amount) {
        ItemKey key = storm.streams().offers().key(id);
        if (key == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (storm.streams().sendFor(level, key, amount, this) > 0) {
            player.displayClientMessage(Component.translatable("message.thaumation.eddy.coming"), true);
        } else if (!storm.contents().insert(key.toStack(1), true, level.registryAccess()).isEmpty()) {
            player.displayClientMessage(storm.whyFull(key.toStack(1)), true);
        }
    }

    /** What this player sent for has come. It stays in the storm if they have no room or look no longer. */
    public void handOver(ItemKey key, int count) {
        Vault.Entry<ItemKey> entry = storm.contents().vault().entry(key);
        if (entry != null && player.containerMenu == this && stillValid(player)) {
            takeToInventory(entry.id(), count);
            broadcastChanges();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return ready() && Container.stillValidBlockEntity(storm, player);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (storm == null || !(player instanceof ServerPlayer to)) {
            return;
        }
        storm.streams().watch();
        making.tell(to, storm);
        Vault<ItemKey> vault = storm.contents().vault();
        Offers offers = storm.streams().offers();
        if (revision == vault.revision() && limits.equals(vault.limits()) && offeredRevision == offers.revision()) {
            return;
        }
        offeredRevision = offers.revision();
        Map<Integer, Long> now = new LinkedHashMap<>();
        vault.entries().forEach(e -> now.put(e.id(), e.count()));
        now.putAll(offers.amounts());
        Map<Integer, Long> changes = changesTo(now);
        List<ElsewherePayload.Kind> moved = new ArrayList<>();
        changes.entrySet().removeIf(change -> {
            int id = change.getKey();
            if (elsewhere(id)) {
                moved.add(new ElsewherePayload.Kind(id, change.getValue() == 0 ? ItemStack.EMPTY : offers.key(id).toStack(1), change.getValue()));
            }
            return elsewhere(id);
        });
        for (int i = 0; i < moved.size(); i += KINDS_PER_PACKET) {
            ElsewherePayload part = new ElsewherePayload(containerId, List.copyOf(moved.subList(i, Math.min(moved.size(), i + KINDS_PER_PACKET))));
            receive(part);
            PacketDistributor.sendToPlayer(to, part);
        }
        revision = vault.revision();
        EddyAmountsPayload payload =
                new EddyAmountsPayload(containerId, vault.limits().kinds(), vault.limits().items(), vault.usedItems(), changes);
        receive(payload);
        PacketDistributor.sendToPlayer(to, payload);
    }

    void receive(EddyAmountsPayload payload) {
        limits = new Vault.Limits(payload.kindLimit(), payload.itemLimit());
        total = payload.total();
        change(payload.amounts());
        if (player.level().isClientSide) {
            revision++;
        }
    }

    void receive(ElsewherePayload payload) {
        for (ElsewherePayload.Kind kind : payload.kinds()) {
            if (kind.amount() > 0) {
                offered.put(kind.id(), kind.stack());
            } else {
                offered.remove(kind.id());
            }
            change(Map.of(kind.id(), kind.amount()));
        }
        if (player.level().isClientSide) {
            revision++;
        }
    }

    @Override
    public Map<Integer, ItemStack> shown() {
        Map<Integer, ItemStack> all = new LinkedHashMap<>(offered);
        if (storm != null) {
            all.putAll(storm.shown());
        }
        return all;
    }

    /** How many kinds the storm itself holds. */
    public int kinds() {
        return amounts().size() - offered.size();
    }

    /** All of them only ever grow, so the sum changes with any. */
    @Override
    public int shownRevision() {
        return revision + making.revision() + (storm == null ? 0 : storm.shownRevision());
    }

    public Vault.Limits limits() {
        return limits;
    }

    public long total() {
        return total;
    }
}
