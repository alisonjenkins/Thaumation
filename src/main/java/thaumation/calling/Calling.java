package thaumation.calling;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Config;
import thaumation.Lore;
import thaumation.Permission;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.Nearby;
import thaumation.block.Sightline;
import thaumation.calling.CallingEventPayload.Kind;
import thaumation.storage.StormState;

/**
 * Wakes a sleeping storm. The storm keeps this only while it lasts, and saves no more than that there was one: a Calling that the
 * world closed on has failed.
 */
public final class Calling {
    /** Between two looks at whether the jars and the Moorings are still there. */
    private static final int LOOK_TICKS = 10;
    private static final int WAND_REACH = 24;
    /** The cosine of how far beside a Mooring a wand can point and still mean it: about 8 degrees. */
    private static final double WAND_AIM = 0.99;

    private final EddyHeartBlockEntity storm;
    private final ServerPlayer starter;
    private final Set<BlockPos> jars;
    private final Pulls<BlockPos, Want> pulls;
    private final int drink = Config.CALLING_ESSENTIA.get();
    private final int leave = Config.CALLING_LEAVE.get();
    private List<BlockPos> moorings;

    private Calling(EddyHeartBlockEntity storm, ServerPlayer starter, Set<BlockPos> jars, Pulls<BlockPos, Want> pulls, List<BlockPos> moorings) {
        this.storm = storm;
        this.starter = starter;
        this.jars = jars;
        this.pulls = pulls;
        this.moorings = moorings;
    }

    /** A wand on the Heart of a storm that is not awake. */
    public static void touchHeart(ServerPlayer player, EddyHeartBlockEntity storm) {
        if (storm.calling() != null) {
            say(player, "under_way");
        } else if (storm.state().phase() == StormState.Phase.WAITING) {
            player.displayClientMessage(storm.quiet(), true);
        } else if (!Lore.THE_CALLING.knownTo(player)) {
            say(player, "unknown");
        } else if (!Permission.mayOpen(player, storm.getBlockPos())) {
            say(player, "forbidden");
        } else {
            begin(player, storm);
        }
    }

    private static void begin(ServerPlayer player, EddyHeartBlockEntity storm) {
        ServerLevel level = player.serverLevel();
        List<BlockPos> moorings = storm.filledMoorings();
        int needed = Config.CALLING_MOORINGS.get();
        if (moorings.size() < needed) {
            player.displayClientMessage(Component.translatable("message.thaumation.calling.moorings", needed, moorings.size()), true);
            return;
        }
        int size = Config.CALLING_ESSENTIA.get();
        List<BlockPos> jars = Jars.near(level, storm.getBlockPos(), Config.CALLING_REACH.get());
        jars.removeIf(pos -> !Permission.mayOpen(player, pos));
        Map<Want, Integer> drinks = Jars.drinks(level, jars, size);
        Want scarcest = drinks.entrySet().stream().min(Comparator.comparingInt(Map.Entry::getValue)).orElseThrow().getKey();
        Random random = new Random(level.random.nextLong());
        List<Want> plan = Pulls.plan(drinks, Config.CALLING_PULLS.get(), random);
        if (drinks.get(scarcest) == 0 || plan.size() < Config.CALLING_PULLS.get()) {
            player.displayClientMessage(Component.translatable("message.thaumation.calling.essentia", scarcest.title()), true);
            return;
        }
        Pulls.Rules rules = new Pulls.Rules(plan.size(), Config.CALLING_WINDOW.get(), Config.CALLING_LENGTH.get(), Config.CALLING_SLIPS.get());
        storm.call(new Calling(storm, player, Set.copyOf(jars), new Pulls<>(rules, plan, random), moorings));
        say(player, "begun");
    }

    /** A wand on a Mooring. False if no storm wants anything there, so that the touch can mean something else. */
    public static boolean touchMooring(Player player, BlockPos mooring) {
        for (EddyHeartBlockEntity storm : storms(player.level(), mooring, 0)) {
            if (storm.pulled().contains(mooring)) {
                return !(player instanceof ServerPlayer toucher) || storm.calling().answer(toucher, mooring);
            }
        }
        return false;
    }

    /** Every storm that could pull at a Mooring this far from {@code middle}. */
    private static List<EddyHeartBlockEntity> storms(Level level, BlockPos middle, int reach) {
        return Nearby.blockEntities(level, middle, reach + Config.MOORING_REACH.get()).stream()
                .filter(EddyHeartBlockEntity.class::isInstance).map(EddyHeartBlockEntity.class::cast).toList();
    }

    private boolean answer(ServerPlayer player, BlockPos mooring) {
        Pulls.Pull<BlockPos, Want> pull = pulls.at(mooring);
        if (pull == null) {
            return false;
        }
        if (!Permission.mayOpen(player, storm.getBlockPos())) {
            say(player, "forbidden");
            return true;
        }
        ServerLevel level = player.serverLevel();
        BlockPos jar = Jars.drink(level, jars, mooring, pull.want(), drink, pos -> Permission.mayOpen(player, pos));
        if (jar != null) {
            pulls.answer(pull);
            tell(level, Kind.ANSWERED, mooring, jar, pull.want());
            storm.showCalling();
        } else if (suppliesLast(level)) {
            say(player, "forbidden");
        } else {
            fail();
        }
        return true;
    }

    /** A wand can also point at a Mooring from afar, which is easier than walking there with a headset on. */
    public static void pointed(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getItemStack().getItem() instanceof FocusCaster) || event.getEntity().isSpectator()) {
            return;
        }
        Vec3 eye = event.getEntity().getEyePosition();
        Vec3 look = event.getEntity().getLookAngle();
        BlockPos best = null;
        double bestAim = WAND_AIM;
        for (EddyHeartBlockEntity storm : storms(event.getLevel(), event.getEntity().blockPosition(), WAND_REACH)) {
            for (BlockPos mooring : storm.pulled()) {
                Vec3 to = Vec3.atCenterOf(mooring).subtract(eye);
                double aim = to.normalize().dot(look);
                if (aim > bestAim && to.lengthSqr() < WAND_REACH * WAND_REACH && Sightline.clear(event.getLevel(), eye, mooring)) {
                    best = mooring;
                    bestAim = aim;
                }
            }
        }
        if (best != null && touchMooring(event.getEntity(), best)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public void tick(ServerLevel level) {
        if (starter.isRemoved() || !starter.isAlive() || starter.level() != level
                || starter.distanceToSqr(Vec3.atCenterOf(storm.getBlockPos())) > (double) leave * leave) {
            fail();
            return;
        }
        if (pulls.age() % LOOK_TICKS == 0) {
            moorings = storm.filledMoorings();
            if (moorings.size() < Config.CALLING_MOORINGS.get() || !suppliesLast(level)
                    || pulls.open().stream().anyMatch(pull -> !moorings.contains(pull.mooring()))) {
                fail();
                return;
            }
        }
        Pulls.Step<BlockPos, Want> step = pulls.tick(moorings);
        for (Pulls.Pull<BlockPos, Want> slipped : step.slipped()) {
            tell(level, Kind.SLIPPED, slipped.mooring(), slipped.mooring(), slipped.want());
        }
        if (pulls.lost()) {
            fail();
        } else if (pulls.won()) {
            storm.called(true);
            tell(level, Kind.WON, storm.getBlockPos(), storm.getBlockPos(), Want.ORDO);
        } else if (step.begun() != null || !step.slipped().isEmpty()) {
            storm.showCalling();
        }
    }

    private boolean suppliesLast(ServerLevel level) {
        Map<Want, Integer> drinks = Jars.drinks(level, jars, drink);
        return pulls.needs().entrySet().stream().allMatch(need -> drinks.get(need.getKey()) >= need.getValue());
    }

    /** Nobody has to be to blame: the Heart may have been broken. */
    public void fail() {
        storm.called(false);
        spoil((ServerLevel) storm.getLevel(), storm.getBlockPos());
    }

    /** All the harm that a failed Calling does. */
    public static void spoil(ServerLevel level, BlockPos heart) {
        if (Config.CALLING_FLUX.get() > 0) {
            AuraHelper.polluteAura(level, heart, Config.CALLING_FLUX.get(), true);
        }
        tell(level, heart, Kind.LOST, heart, heart, Want.ORDO);
    }

    public List<BlockPos> pulled() {
        return pulls.open().stream().map(Pulls.Pull::mooring).toList();
    }

    public CallingPayload shown() {
        return new CallingPayload(storm.getBlockPos(), true, pulls.progress(), pulls.slips(),
                pulls.open().stream().map(p -> new CallingPayload.Pull(p.mooring(), p.want(), Math.max(0, p.until() - pulls.age()),
                        Config.CALLING_WINDOW.get())).toList());
    }

    private void tell(ServerLevel level, Kind kind, BlockPos at, BlockPos from, Want want) {
        tell(level, storm.getBlockPos(), kind, at, from, want);
    }

    private static void tell(ServerLevel level, BlockPos heart, Kind kind, BlockPos at, BlockPos from, Want want) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(heart),
                new CallingEventPayload(heart, kind, at, from, want));
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.thaumation.calling." + key), true);
    }
}
