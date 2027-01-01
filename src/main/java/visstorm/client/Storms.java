package visstorm.client;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import visstorm.VisStorm;
import visstorm.block.StormBlockEntity;

/** Every storm this client has drawn, and the clock they share. */
public final class Storms {
    private static final long CAPTURE_NANOS = 3_000_000;
    private static final double LONGEST_STEP = .1;

    private static final Map<StormBlockEntity, StormView> VIEWS = new IdentityHashMap<>();
    private static Gpu gpu;
    private static boolean broken;
    private static boolean enabled = true;
    private static boolean running = true;

    private static long frame;
    private static long lastNanos;
    private static double seconds;
    private static long captureUntil;
    private static Object shaderPack;

    private Storms() {
    }

    /** For measuring: a storm that is not drawn costs nothing. */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** For comparing pictures: a storm that is not running hangs still. */
    public static void setRunning(boolean on) {
        running = on;
    }

    /** One line for logs and tests. */
    public static String describe() {
        if (gpu == null) {
            return "no storm drawn yet" + (broken ? ", drawing failed" : "");
        }
        int items = 0;
        int waiting = 0;
        long quads = 0;
        int calls = 0;
        for (StormView view : VIEWS.values()) {
            items += view.items();
            waiting += view.waiting();
            quads += view.quads();
            calls += view.batches().size();
        }
        return "%d storms, %d items (%d waiting), %d quads, %d draw calls, %d kinds captured, %.1f MB".formatted(
                VIEWS.size(), items, waiting, quads, calls, gpu.arena().kinds(), GpuBuffer.total() / 1e6);
    }

    static void frameStarts() {
        long now = System.nanoTime();
        seconds = !running || Minecraft.getInstance().isPaused() ? 0 : Math.min(LONGEST_STEP, (now - lastNanos) / 1e9);
        lastNanos = now;
        captureUntil = 0;
        frame++;
        VIEWS.entrySet().removeIf(e -> {
            if (!e.getKey().isRemoved() && e.getKey().getLevel() == Minecraft.getInstance().level) {
                return false;
            }
            e.getValue().free();
            return true;
        });
    }

    static List<StormBlockEntity> near(Vec3 camera, double distance) {
        return VIEWS.keySet().stream().filter(storm -> storm.getBlockPos().closerToCenterThan(camera, distance)).toList();
    }

    static StormView view(StormBlockEntity storm) {
        return VIEWS.get(storm);
    }

    /** The storm's view, worked out for this frame; null if it must not be drawn. */
    static StormView updated(StormBlockEntity storm) {
        if (!enabled || broken) {
            return null;
        }
        if (gpu == null) {
            try {
                gpu = new Gpu();
            } catch (RuntimeException e) {
                broken = true;
                VisStorm.LOG.error("Storms will not be drawn: this graphics driver refused their programs", e);
                return null;
            }
        }
        if (captureUntil == 0) {
            captureUntil = System.nanoTime() + CAPTURE_NANOS;
            if (shaderPack != ShaderPack.identity()) {
                shaderPack = ShaderPack.identity();
                forget();
            }
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        StormView view = VIEWS.computeIfAbsent(storm, s -> new StormView(s.getBlockPos()));
        view.update(gpu, storm, frame, seconds, camera, captureUntil);
        return view;
    }

    /** Models, textures or the world have changed, so captured items may be wrong or no longer needed. */
    static void forget() {
        Capture.forgetSprites();
        if (gpu != null) {
            gpu.arena().clear();
        }
    }
}
