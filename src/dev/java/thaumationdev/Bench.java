package thaumationdev;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Locale;
import org.lwjgl.opengl.GL33C;
import org.slf4j.LoggerFactory;

/** Times whole frames: the gap between frames, the render thread's work, and the GPU's work. */
final class Bench {
    private static final int RING = 16;
    private static final int MAX_FRAMES = 200_000;

    private final int[] queries = new int[RING * 2];
    private final long[] interval = new long[MAX_FRAMES];
    private final long[] cpu = new long[MAX_FRAMES + 1];
    private final long[] gpu = new long[MAX_FRAMES + RING];
    private String label;
    private int count;
    private int gpuCount;
    private int issued;
    private int read;
    private long started;
    private boolean open;

    void start(String name) {
        if (queries[0] == 0) {
            GL33C.glGenQueries(queries);
        }
        label = name;
        count = gpuCount = issued = read = 0;
        started = 0;
    }

    void frameStart() {
        if (label == null || count >= MAX_FRAMES) {
            return;
        }
        long now = System.nanoTime();
        if (started != 0) {
            interval[count++] = now - started;
        }
        started = now;
        collect(issued - read >= RING);
        GL33C.glQueryCounter(queries[issued % RING * 2], GL33C.GL_TIMESTAMP);
        open = true;
    }

    void frameEnd() {
        if (!open) {
            return;
        }
        open = false;
        GL33C.glQueryCounter(queries[issued % RING * 2 + 1], GL33C.GL_TIMESTAMP);
        issued++;
        cpu[count] = System.nanoTime() - started;
    }

    private void collect(boolean wait) {
        while (read < issued && (wait || GL33C.glGetQueryObjecti(queries[read % RING * 2 + 1], GL33C.GL_QUERY_RESULT_AVAILABLE) != 0)) {
            wait = false;
            gpu[gpuCount++] = GL33C.glGetQueryObjecti64(queries[read % RING * 2 + 1], GL33C.GL_QUERY_RESULT)
                    - GL33C.glGetQueryObjecti64(queries[read % RING * 2], GL33C.GL_QUERY_RESULT);
            read++;
        }
    }

    void finish(Path csv) {
        while (read < issued) {
            collect(true);
        }
        String row = String.format(Locale.ROOT, "%s,%d,%s,%s,%s%n", label, count, stats(interval, count), stats(cpu, count), stats(gpu, gpuCount));
        try {
            if (!Files.exists(csv)) {
                Files.writeString(csv, "label,frames,frame_median_ms,frame_p95,frame_p99,cpu_median_ms,cpu_p95,cpu_p99,gpu_median_ms,gpu_p95,gpu_p99\n");
            }
            Files.writeString(csv, row, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("writing " + csv, e);
        }
        LoggerFactory.getLogger("thaumationdev").info("SCRIPT bench {}", row.strip());
        label = null;
    }

    private static String stats(long[] nanos, int n) {
        long[] sorted = Arrays.copyOf(nanos, n);
        Arrays.sort(sorted);
        return String.format(Locale.ROOT, "%.3f,%.3f,%.3f", at(sorted, .5), at(sorted, .95), at(sorted, .99));
    }

    private static double at(long[] sorted, double q) {
        return sorted.length == 0 ? Double.NaN : sorted[(int) (q * (sorted.length - 1))] / 1e6;
    }
}
