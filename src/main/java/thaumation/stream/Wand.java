package thaumation.stream;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import thaumation.Config;
import thaumation.Permission;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.Sightline;

/** Joining Hearts, Rings and Spouts with a wand, one touch after the other. */
public final class Wand {
    /** {@code chosen} is false where the light only followed the wand to the end of the last ribbon. */
    private record Hold(GlobalPos place, boolean chosen) {
    }

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();

    private Wand() {
    }

    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        HOLDS.remove(event.getEntity().getUUID());
    }

    public static void touch(ServerPlayer player, BlockPos touched) {
        BlockPos pos = touched.immutable();
        ServerLevel level = player.serverLevel();
        Hold hold = HOLDS.get(player.getUUID());
        BlockPos from = hold != null && hold.place.dimension() == level.dimension() && level.isLoaded(hold.place.pos())
                && isPlace(level, hold.place.pos()) ? hold.place.pos() : null;
        if (from == null) {
            hold(player, pos);
        } else if (from.equals(pos)) {
            if (hold.chosen) {
                HOLDS.remove(player.getUUID());
                say(player, "let_go");
            } else {
                hold(player, pos);
            }
        } else {
            Streams mine = streamsAt(level, from);
            if (mine != null && mine.web().contains(pos) && mine.web().contains(from)) {
                if (!hold.chosen) {
                    hold(player, pos);
                    return;
                }
                if (mine.web().joined(from, pos)) {
                    if (mayChange(player, mine)) {
                        mine.part(level, from, pos);
                        HOLDS.remove(player.getUUID());
                        say(player, "parted");
                    }
                    return;
                }
            }
            join(player, level, from, pos);
        }
    }

    /**
     * The storm whose light this player's wand holds, for something at {@code to} that is no part of a stream. Null, and the
     * player is told why, if there is none or it does not answer to them.
     */
    @Nullable
    public static EddyHeartBlockEntity offered(ServerPlayer player, BlockPos to) {
        ServerLevel level = player.serverLevel();
        Hold hold = HOLDS.get(player.getUUID());
        if (hold == null || hold.place.dimension() != level.dimension() || !level.isLoaded(hold.place.pos()) || !isPlace(level, hold.place.pos())) {
            say(player, "storm_first");
            return null;
        }
        Streams streams = streamsAt(level, hold.place.pos());
        if (streams == null) {
            say(player, asleep(level, hold.place.pos()) ? "asleep" : "no_heart");
            return null;
        }
        if (tooFar(streams, to)) {
            say(player, "too_far");
            return null;
        }
        return mayChange(player, streams) ? streams.heart() : null;
    }

    public static void letGo(ServerPlayer player) {
        HOLDS.remove(player.getUUID());
    }

    private static void join(ServerPlayer player, ServerLevel level, BlockPos from, BlockPos to) {
        Streams a = streamsAt(level, from);
        Streams b = streamsAt(level, to);
        Streams streams = a != null ? a : b;
        boolean fromEnds = isEnd(level, from);
        boolean toEnds = isEnd(level, to);
        String refusal = streams == null ? asleep(level, from) || asleep(level, to) ? "asleep" : "no_heart"
                : a != null && b != null && a != b || a == null && asleep(level, from) || b == null && asleep(level, to) ? "other_eddy"
                : fromEnds && toEnds ? "spouts"
                : Streams.distance(from, to) > Config.STREAM_LINK.get() || tooFar(streams, from) || tooFar(streams, to) ? "too_far"
                : !Sightline.clear(level, from, to) ? "obstructed"
                : full(streams, from, to) ? "too_many" : null;
        if (refusal != null) {
            say(player, refusal);
            return;
        }
        if (!mayChange(player, streams)) {
            return;
        }
        streams.join(from, fromEnds, to, toEnds);
        for (BlockPos place : new BlockPos[] {from, to}) {
            if (level.getBlockEntity(place) instanceof StreamNodeBlockEntity node) {
                node.setHeart(streams.heart().getBlockPos());
                if (node instanceof SpoutBlockEntity spout) {
                    spout.told(player);
                }
            }
        }
        if (toEnds) {
            HOLDS.remove(player.getUUID());
        } else {
            HOLDS.put(player.getUUID(), new Hold(GlobalPos.of(level.dimension(), to), false));
        }
        say(player, streams.thirsty() ? "no_motus" : "joined");
    }

    private static boolean mayChange(ServerPlayer player, Streams streams) {
        if (!streams.heart().awake()) {
            player.displayClientMessage(streams.heart().quiet(), true);
            return false;
        }
        boolean may = Permission.mayOpen(player, streams.heart().getBlockPos());
        if (!may) {
            say(player, "forbidden");
        }
        return may;
    }

    private static void hold(ServerPlayer player, BlockPos pos) {
        HOLDS.put(player.getUUID(), new Hold(GlobalPos.of(player.level().dimension(), pos), true));
        say(player, "begun");
    }

    private static boolean isPlace(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity instanceof EddyHeartBlockEntity || entity instanceof StreamNodeBlockEntity;
    }

    private static boolean isEnd(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StreamNodeBlockEntity node && node.isEnd();
    }

    @Nullable
    private static Streams streamsAt(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity instanceof EddyHeartBlockEntity heart ? heart.streams()
                : entity instanceof StreamNodeBlockEntity node ? node.streams() : null;
    }

    /** True if its Heart is not loaded, and so cannot be asked. */
    private static boolean asleep(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StreamNodeBlockEntity node && node.heart() != null && !level.isLoaded(node.heart());
    }

    private static boolean tooFar(Streams streams, BlockPos pos) {
        return Streams.distance(streams.heart().getBlockPos(), pos) > streams.heart().streamReach();
    }

    private static boolean full(Streams streams, BlockPos from, BlockPos to) {
        int more = 0;
        for (BlockPos pos : new BlockPos[] {from, to}) {
            more += streams.web().contains(pos) || pos.equals(streams.heart().getBlockPos()) ? 0 : 1;
        }
        return streams.web().size() + more > Config.STREAM_PLACES.get();
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.thaumation.stream." + key), true);
    }
}
