package thaumation.zephyr;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import thaumation.Config;
import thaumation.Permission;

/** The chests near one dish that one player may open, for as long as that player has its screen open. */
public final class Surroundings {
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos dish;
    /** Asking again would repeat the notice that the chest's owner has set, so a refusal lasts until the screen is reopened. */
    private final Set<BlockPos> refused = new HashSet<>();

    private List<Chest> chests = List.of();
    private boolean tooMany;
    private long lookedAt = -1;

    public Surroundings(ServerPlayer player, BlockPos dish) {
        this.player = player;
        this.level = player.serverLevel();
        this.dish = dish.immutable();
    }

    /** Nearest first. Every chest is checked again, but no more than once in a tick. */
    public List<Chest> chests() {
        if (lookedAt != level.getGameTime()) {
            look();
        }
        return chests;
    }

    public boolean tooMany() {
        return tooMany;
    }

    public void look() {
        lookedAt = level.getGameTime();
        int limit = Config.ZEPHYR_CHESTS.get();
        List<Chest> found = new ArrayList<>();
        tooMany = false;
        for (Chest chest : nearby()) {
            if (!mayOpen(chest)) {
                continue;
            }
            if (found.size() == limit) {
                tooMany = true;
                break;
            }
            found.add(chest);
        }
        chests = List.copyOf(found);
    }

    private List<Chest> nearby() {
        int reach = Config.ZEPHYR_REACH.get();
        List<BlockPos> places = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(dish.getX() - reach); x <= SectionPos.blockToSectionCoord(dish.getX() + reach); x++) {
            for (int z = SectionPos.blockToSectionCoord(dish.getZ() - reach); z <= SectionPos.blockToSectionCoord(dish.getZ() + reach); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    chunk.getBlockEntities().keySet().stream().filter(pos -> pos.closerThan(dish, reach + 0.01)).forEach(places::add);
                }
            }
        }
        Set<Chest> found = new LinkedHashSet<>();
        for (BlockPos place : places) {
            Chest chest = Chest.at(level, place);
            if (chest != null) {
                found.add(chest);
            }
        }
        return found.stream().sorted(Comparator.<Chest>comparingDouble(chest -> chest.distanceTo(dish)).thenComparing(Chest::pos)).toList();
    }

    /** The two halves of a double chest can lie on different people's land. */
    private boolean mayOpen(Chest chest) {
        return mayOpen(chest.pos()) && (chest.otherHalf() == null || mayOpen(chest.otherHalf()));
    }

    private boolean mayOpen(BlockPos pos) {
        if (player.isSpectator() || refused.contains(pos)) {
            return false;
        }
        if (Permission.mayOpen(player, pos)) {
            return true;
        }
        refused.add(pos);
        return false;
    }
}
