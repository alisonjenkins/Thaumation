package thaumation.menu;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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

public final class EddyMenu extends SearchMenu {
    public static final int INVENTORY_Y = 138;

    @Nullable
    private final EddyHeartBlockEntity storm;
    private Vault.Limits limits = new Vault.Limits(0, 0);
    private long total;
    private int revision = -1;

    public EddyMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(Thaumation.EDDY_MENU.get(), containerId, inventory, INVENTORY_Y);
        storm = player.level().getBlockEntity(pos) instanceof EddyHeartBlockEntity found ? found : null;
    }

    @Override
    protected boolean ready() {
        return storm != null && storm.awake();
    }

    @Override
    protected ItemStack take(int id, int amount, boolean simulate) {
        return simulate ? storm.contents().extract(id, amount, true) : storm.extract(id, amount);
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
    public boolean stillValid(Player player) {
        return ready() && Container.stillValidBlockEntity(storm, player);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (storm == null || !(player instanceof ServerPlayer to)) {
            return;
        }
        Vault<ItemKey> vault = storm.contents().vault();
        if (revision == vault.revision() && limits.equals(vault.limits())) {
            return;
        }
        Map<Integer, Long> now = new LinkedHashMap<>();
        vault.entries().forEach(e -> now.put(e.id(), e.count()));
        revision = vault.revision();
        EddyAmountsPayload payload =
                new EddyAmountsPayload(containerId, vault.limits().kinds(), vault.limits().items(), vault.usedItems(), changesTo(now));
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

    @Override
    public Map<Integer, ItemStack> shown() {
        return storm == null ? Map.of() : storm.shown();
    }

    /** Both only ever grow, so the sum changes with either. */
    @Override
    public int shownRevision() {
        return revision + (storm == null ? 0 : storm.shownRevision());
    }

    public Vault.Limits limits() {
        return limits;
    }

    public long total() {
        return total;
    }
}
