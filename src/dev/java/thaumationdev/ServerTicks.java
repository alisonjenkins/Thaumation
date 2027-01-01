package thaumationdev;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** How long the server works on each tick, all of it included. */
final class ServerTicks {
    private final List<Long> times = new ArrayList<>();
    private String label;
    private long started;

    ServerTicks() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerTickEvent.Pre e) -> started = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerTickEvent.Post e) -> ended());
    }

    synchronized void start(String name) {
        label = name;
        times.clear();
    }

    private synchronized void ended() {
        if (label != null) {
            times.add(System.nanoTime() - started);
        }
    }

    synchronized void finish() {
        List<Long> sorted = times.stream().sorted().toList();
        LogUtils.getLogger().info("SCRIPT ticks {}: {} ticks, median {} ms, p95 {} ms, mean {} ms", label, sorted.size(),
                ms(sorted.get(sorted.size() / 2)), ms(sorted.get(sorted.size() * 95 / 100)),
                ms(sorted.stream().mapToLong(t -> t).average().orElse(0)));
        label = null;
    }

    private static String ms(double nanos) {
        return String.format(Locale.ROOT, "%.3f", nanos / 1e6);
    }
}
