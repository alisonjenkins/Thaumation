package thaumationdev;

import com.mojang.logging.LogUtils;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * How long the server works on each tick, all of it included: by the clock, and by what its thread got of the processor,
 * which other programs on the same machine disturb less. ComputerCraft's own threads are counted beside it, and so is land
 * that was loaded meanwhile.
 */
final class ServerTicks {
    private final List<Long> times = new ArrayList<>();
    private String label;
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    private final List<Long> work = new ArrayList<>();
    private long started;
    private long workStarted;
    private long computersStarted;
    private int landLoaded;

    ServerTicks() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerTickEvent.Pre e) -> {
            started = System.nanoTime();
            workStarted = THREADS.getCurrentThreadCpuTime();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerTickEvent.Post e) -> ended());
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> loaded(e.getLevel().isClientSide()));
    }

    synchronized void start(String name) {
        label = name;
        times.clear();
        work.clear();
        computersStarted = computers();
        landLoaded = 0;
    }

    private synchronized void loaded(boolean onClient) {
        if (!onClient) {
            landLoaded++;
        }
    }

    private synchronized void ended() {
        if (label != null) {
            times.add(System.nanoTime() - started);
            work.add(THREADS.getCurrentThreadCpuTime() - workStarted);
        }
    }

    synchronized void finish() {
        List<Long> sorted = times.stream().sorted().toList();
        LogUtils.getLogger().info("SCRIPT ticks {}: {} ticks, median {} ms, p95 {} ms, mean {} ms", label, sorted.size(),
                ms(sorted.get(sorted.size() / 2)), ms(sorted.get(sorted.size() * 95 / 100)),
                ms(sorted.stream().mapToLong(t -> t).average().orElse(0)));
        List<Long> worked = work.stream().sorted().toList();
        LogUtils.getLogger().info("SCRIPT ticks {}: processor median {} ms, mean {} ms, and {} ms on the threads of computers", label,
                ms(worked.get(worked.size() / 2)), ms(worked.stream().mapToLong(t -> t).average().orElse(0)),
                ms((computers() - computersStarted) / (double) worked.size()));
        LogUtils.getLogger().info("SCRIPT ticks {}: {} chunks loaded", label, landLoaded);
        label = null;
    }

    private static long computers() {
        long all = 0;
        for (ThreadInfo thread : THREADS.getThreadInfo(THREADS.getAllThreadIds())) {
            if (thread != null && thread.getThreadName().startsWith("ComputerCraft")) {
                all += Math.max(0, THREADS.getThreadCpuTime(thread.getThreadId()));
            }
        }
        return all;
    }

    private static String ms(double nanos) {
        return String.format(Locale.ROOT, "%.3f", nanos / 1e6);
    }
}
