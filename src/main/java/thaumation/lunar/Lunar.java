package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import dan200.computercraft.api.ComputerCraftAPI;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import thaumation.golem.LunarHead;

/** Lunar Mind golems think with ComputerCraft's computers. Nothing outside this package may touch it unless that mod is loaded. */
public final class Lunar {
    private static final Map<Entity, LunarMind> MINDS = new IdentityHashMap<>();

    private Lunar() {
    }

    public static void start(IEventBus bus) {
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> ComputerCraftAPI.registerAPIFactory(computer -> {
            LunarMind mind = computer.getComponent(LunarMind.COMPONENT);
            return mind == null ? null : new GolemApi(computer, mind);
        })));
        LunarHead.wake(Lunar::think);
        NeoForge.EVENT_BUS.addListener(Lunar::tick);
        NeoForge.EVENT_BUS.addListener(Lunar::leave);
        NeoForge.EVENT_BUS.addListener(Lunar::touch);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GolemWork::dropped);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> MINDS.clear());
    }

    /** Null for anything but a Lunar Mind golem that has been in the world for a tick. */
    public static LunarMind of(Entity golem) {
        return MINDS.get(golem);
    }

    private static void think(IGolemAPI golem) {
        if (!golem.level().isClientSide() && golem.asEntity() instanceof Mob body && !body.isRemoved()) {
            MINDS.computeIfAbsent(body, b -> new LunarMind(golem, body));
        }
    }

    /** Not from the golem's own tick, which does not come while a fetter holds it. */
    private static void tick(ServerTickEvent.Post event) {
        for (Map.Entry<Entity, LunarMind> entry : List.copyOf(MINDS.entrySet())) {
            if (!entry.getValue().tick()) {
                forget(entry.getKey());
            }
        }
    }

    private static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            forget(event.getEntity());
        }
    }

    private static void forget(Entity golem) {
        LunarMind mind = MINDS.remove(golem);
        if (mind != null) {
            mind.close();
        }
    }

    private static void touch(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || player.isShiftKeyDown()
                || player.isSpectator() || !(event.getTarget() instanceof IGolemAPI golem) || !LunarHead.isWornBy(golem)
                || !golem.ownerIdentity().filter(player.getUUID()::equals).isPresent()) {
            return;
        }
        LunarMind mind = of(event.getTarget());
        if (player instanceof ServerPlayer server && mind != null) {
            mind.open(server);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        event.setCanceled(true);
    }
}
