package thaumationdev;

import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.mojang.brigadier.StringReader;
import com.mojang.logging.LogUtils;
import dan200.computercraft.api.ComputerCraftAPI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;

/** Golems for scripts, owned by whoever plays. */
final class Golems {
    private static final Path PROGRAMS = Path.of(System.getProperty("thaumation.script", ".")).resolveSibling("lua");

    private static final List<Integer> DESKS = new ArrayList<>();

    private Golems() {
    }

    static void desk(ServerLevel level, BlockPos pos, String program) throws Exception {
        int id = ComputerCraftAPI.createUniqueNumberedSaveDir(level.getServer(), "computer");
        Minds.write(level.getServer(), id, "startup.lua", Files.readString(PROGRAMS.resolve(program + ".lua")));
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "lunar_mind")).defaultBlockState());
        CompoundTag tag = new CompoundTag();
        tag.putInt("ComputerId", id);
        tag.putBoolean("On", true);
        level.getBlockEntity(pos).loadWithComponents(tag, level.registryAccess());
        DESKS.add(id);
    }

    static void mode(ServerLevel level, String word) {
        DESKS.forEach(id -> Minds.write(level.getServer(), id, "mode", word));
    }

    static void asked(ServerLevel level, String name) {
        LogUtils.getLogger().info("SCRIPT asked {}: {}", name, DESKS.stream().map(id -> Minds.read(level.getServer(), id, "asked")).toList());
    }

    /** x y z lunar|lunar-plain-arms|ordinary|thaumium-flyer program|- [item count]... */
    static void make(ServerLevel level, String[] a) throws Exception {
        UUID owner = level.getServer().getPlayerList().getPlayers().getFirst().getUUID();
        Mob golem = Minds.make(level, Vec3.atBottomCenterOf(Hands.pos(a, 0)), a[3].startsWith("thaumium") ? "thaumium" : "iron",
                switch (a[3]) {
                    case "lunar" -> Minds.Build.WORKER;
                    case "lunar-plain-arms" -> Minds.Build.ARMLESS;
                    case "thaumium-flyer" -> new Minds.Build("thaumaturge:smart_armored", "claws", "flyer", "fighter");
                    default -> Minds.Build.ORDINARY;
                }, owner);
        if (!a[4].equals("-")) {
            Minds.teach(golem, Files.readString(PROGRAMS.resolve(a[4] + ".lua")));
        }
        for (int i = 5; i + 1 < a.length; i += 2) {
            ((IGolemAPI) golem).hands().hold(new ItemStack(
                    new ItemParser(level.registryAccess()).parse(new StringReader(a[i])).item(), Integer.parseInt(a[i + 1])));
        }
        level.addFreshEntity(golem);
    }

    /** What the golem nearest to x y z has in its hands and has said, and what the player sees of its mind. */
    static void tell(ServerLevel level, BlockPos pos) {
        Mob golem = nearest(level, pos);
        int id = golem.getData(LunarHead.MEMORY.get()).number();
        LogUtils.getLogger().info("SCRIPT golem at {} holds {}, computer {} ({} running), its wheels look {}, said: {}", golem.position(),
                ((IGolemAPI) golem).hands().contents(), id, id < 0 ? 0 : Minds.running(level.getServer(), id),
                Minecraft.getInstance().level.getEntity(golem.getId()).getData(LunarHead.PACE.get()),
                id < 0 ? "" : Minds.said(level.getServer(), id).replace("\n", "; "));
    }

    /** What golems, players and the ground hold, and whether the top of the block at x y z has a seal. */
    static void ground(ServerLevel level, BlockPos pos) {
        AABB around = new AABB(pos).inflate(64);
        LogUtils.getLogger().info("SCRIPT golems hold {}, players {}, on the ground {}, seal {}",
                level.getEntitiesOfClass(Mob.class, around, m -> m instanceof IGolemAPI).stream()
                        .map(m -> ((IGolemAPI) m).hands().contents()).toList(),
                level.players().stream().map(p -> p.getInventory().items.stream().filter(s -> !s.isEmpty()).toList()).toList(),
                level.getEntitiesOfClass(ItemEntity.class, around).stream().map(ItemEntity::getItem).toList(),
                GolemHelper.getSealEntity(level, new SealPos(pos, Direction.UP)));
    }

    /** Touches the golem nearest to x y z with an empty hand, as the player at the keyboard would. */
    static void touch(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameMode.interact(mc.player, mc.level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(16), m -> m instanceof IGolemAPI)
                .stream().min((m, n) -> Double.compare(m.distanceToSqr(Vec3.atCenterOf(pos)), n.distanceToSqr(Vec3.atCenterOf(pos))))
                .orElseThrow(), InteractionHand.MAIN_HAND);
    }

    private static Mob nearest(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(64), m -> m instanceof IGolemAPI).stream()
                .min((m, n) -> Double.compare(m.distanceToSqr(Vec3.atCenterOf(pos)), n.distanceToSqr(Vec3.atCenterOf(pos)))).orElseThrow();
    }
}
