package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarHolders;
import thaumation.golem.LunarMemory;

/** Lunar Mind golems think with ComputerCraft's computers. Nothing may touch this unless {@link ComputerCraftVersion} fits. */
public final class Lunar {
    private static final Map<Entity, LunarMind> MINDS = new IdentityHashMap<>();

    private Lunar() {
    }

    public static void start(IEventBus bus) {
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            ComputerCraftAPI.registerAPIFactory(computer -> {
                LunarMind mind = computer.getComponent(LunarMind.COMPONENT);
                return mind == null ? null : new GolemApi(computer, mind);
            });
            teach(AuraApi::new);
            teach(StormApi::new);
            teach(EngineApi::new);
            teach(SpoutApi::new);
        }));
        DeskMind.start(bus);
        Dusting.start(bus);
        LunarHead.wake(Lunar::think);
        NeoForge.EVENT_BUS.addListener(Lunar::tick);
        NeoForge.EVENT_BUS.addListener(Lunar::leave);
        NeoForge.EVENT_BUS.addListener(Lunar::touch);
        NeoForge.EVENT_BUS.addListener(Introducing::golem);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Giving::touch);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GolemWork::dropped);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Lunar::die);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            MINDS.clear();
            Tally.forget();
            Request.forget();
            Sending.forget();
        });
    }

    /** For every Lunar Mind, on a desk or on a golem, and no other computer. */
    private static void teach(Function<IComputerSystem, ILuaAPI> voice) {
        ComputerCraftAPI.registerAPIFactory(computer ->
                GolemComputer.isOnDesk() || computer.getComponent(LunarMind.COMPONENT) != null ? voice.apply(computer) : null);
    }

    /** Null for anything but a Lunar Mind golem that has been in the world for a tick. */
    public static LunarMind of(Entity golem) {
        return MINDS.get(golem);
    }

    private static void think(IGolemAPI golem) {
        if (!golem.level().isClientSide() && golem.asEntity() instanceof Mob body && body.isAlive()) {
            MINDS.computeIfAbsent(body, b -> new LunarMind(golem, body));
        }
    }

    /** Not from the golem's own tick, which does not come while a fetter holds it. */
    private static void tick(ServerTickEvent.Post event) {
        try {
            for (Map.Entry<Entity, LunarMind> entry : List.copyOf(MINDS.entrySet())) {
                if (!entry.getValue().tick()) {
                    forget(entry.getKey());
                }
            }
        } catch (LinkageError e) {
            Thaumation.LOG.error("This ComputerCraft is not what Lunar Mind golems expect. They will be ordinary golems", e);
            LunarHead.wake(golem -> { });
            MINDS.values().forEach(LunarMind::letGo);
            MINDS.clear();
        }
    }

    /**
     * A dead golem leaves its mind. Its body lies there for another second, and would still have the number if somebody
     * were quick to use the mind again.
     */
    private static void die(LivingDropsEvent event) {
        LivingEntity body = event.getEntity();
        LunarMemory memory = LunarHead.memory(body);
        if (body.level().isClientSide() || !(body instanceof IGolemAPI) || memory.isNone()) {
            return;
        }
        forget(body);
        LunarHolders.of(body.getServer()).letGo(memory.number(), body.getUUID());
        event.getDrops().add(new ItemEntity(body.level(), body.getX(), body.getY(), body.getZ(),
                DeskMind.item(memory, body.registryAccess())));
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
