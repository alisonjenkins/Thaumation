package thaumation.stream;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import thaumation.Config;
import thaumation.block.Sightline;
import thaumation.storage.ItemKey;

/**
 * What was asked for by name, and not by the Sigil of a Spout. It takes turns with the Spouts. None of it is saved: a
 * thing that is on its way when the world stops finds nobody at the end of it, and comes home.
 */
final class Deliveries {
    private static final int MOST_WAITING = 64;

    private final List<Delivery> waiting = new ArrayList<>();
    private final Map<Integer, Delivery> travelling = new HashMap<>();
    private boolean spoutsNext;

    /** False if too many wait already. */
    boolean ask(Delivery delivery) {
        return waiting.size() < MOST_WAITING && waiting.add(delivery);
    }

    /** As {@link #serve}, but lets the Spouts go first every other time. */
    boolean serveInTurn(ServerLevel level, Streams streams) {
        if (spoutsNext) {
            spoutsNext = false;
            return false;
        }
        return serve(level, streams);
    }

    /** Sends the first that can go. False if there is none. */
    boolean serve(ServerLevel level, Streams streams) {
        for (Iterator<Delivery> all = waiting.iterator(); all.hasNext();) {
            Delivery next = all.next();
            if (!next.isWanted()) {
                all.remove();
                next.end(0);
            } else if (next.isReady(level, streams)) {
                all.remove();
                spoutsNext = true;
                var journey = next.setOut(level, streams);
                if (journey == null) {
                    next.end(0);
                } else {
                    next.left(journey.count());
                    if (journey.home()) {
                        next.end(journey.count());
                    } else {
                        travelling.put(journey.id(), next);
                    }
                }
                return true;
            }
        }
        return false;
    }

    /** How many were taken of what has reached the end of its way, or -1 if nobody here waits for it. */
    int land(ServerLevel level, Streams streams, Traffic.Journey<ItemKey, BlockPos> j) {
        Delivery delivery = travelling.remove(j.id());
        if (delivery == null) {
            return -1;
        }
        int taken = delivery.receive(level, streams, j.item(), j.count());
        delivery.end(taken);
        return taken;
    }

    /** Something came home before it reached anybody. */
    void turnedBack(int journey) {
        Delivery delivery = travelling.remove(journey);
        if (delivery != null) {
            delivery.fail("the stream was broken on the way");
            delivery.end(0);
        }
    }

    void clear() {
        clear("the streams of the storm are gone");
    }

    void clear(String reason) {
        for (List<Delivery> all : List.of(waiting, List.copyOf(travelling.values()))) {
            all.forEach(delivery -> {
                delivery.fail(reason);
                delivery.end(0);
            });
        }
        waiting.clear();
        travelling.clear();
    }

    /** A way to somewhere that no stream is joined to: as ever to a Ring or the Heart, and then one ribbon more. */
    @Nullable
    static Web.Way<BlockPos> wayTo(ServerLevel level, Streams streams, BlockPos to) {
        Web<BlockPos> web = streams.web();
        if (Streams.distance(web.root(), to) > streams.heart().streamReach()) {
            return null;
        }
        return web.places().stream().filter(place -> !web.isEnd(place) && web.way(place) != null && !place.equals(to)
                        && Streams.distance(place, to) <= Config.STREAM_LINK.get() && Sightline.loaded(level, place, to))
                .sorted(Comparator.comparingDouble(place -> web.way(place).length() + Streams.distance(place, to)))
                .filter(place -> Sightline.clear(level, place, to)).findFirst().map(place -> {
                    List<BlockPos> path = new ArrayList<>(web.way(place).path());
                    path.add(to.immutable());
                    return Streams.way(path);
                }).orElse(null);
    }
}
