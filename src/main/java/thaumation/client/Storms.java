package thaumation.client;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;

/** Every storm this client has drawn, and the clock they share. */
public final class Storms {
    private static final long CAPTURE_NANOS = 3_000_000;
    private static final double LONGEST_STEP = .1;

    private static final Map<EddyHeartBlockEntity, StormView> VIEWS = new IdentityHashMap<>();
    private static final Map<EddyHeartBlockEntity, StreamShape> STREAMS = new WeakHashMap<>();
    private static Gpu gpu;
    private static boolean broken;
    private static boolean enabled = true;
    private static boolean running = true;

    private static long frame;
    private static long lastNanos;
    private static double seconds;
    private static double clock;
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

    /** For testing: as if the graphics card had refused, or had not. */
    public static void setBroken(boolean on) {
        broken = on;
    }

    /** One line for logs and tests. */
    public static String describe() {
        if (broken) {
            return "storms drawn the plain way";
        }
        if (gpu == null) {
            return "no storm drawn yet";
        }
        int known = 0;
        int items = 0;
        int waiting = 0;
        long quads = 0;
        int calls = 0;
        for (EddyHeartBlockEntity storm : VIEWS.keySet()) {
            known += storm.shown().size();
        }
        for (StormView view : VIEWS.values()) {
            items += view.items();
            waiting += view.waiting();
            List<Drawn> all = new ArrayList<>(view.streams().lights());
            all.add(view.streams().items());
            all.add(view.drawn());
            for (Drawn drawn : all) {
                quads += drawn.quads();
                calls += drawn.calls();
            }
        }
        return "%d storms, %d of %d items (%d waiting), %d quads, %d draw calls, %d kinds captured, %.1f MB".formatted(
                VIEWS.size(), items, known, waiting, quads, calls, gpu.arena().kinds(), GpuBuffer.total() / 1e6);
    }

    static void frameStarts() {
        long now = System.nanoTime();
        seconds = !running || Minecraft.getInstance().isPaused() ? 0 : Math.min(LONGEST_STEP, (now - lastNanos) / 1e9);
        clock += seconds;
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

    static List<EddyHeartBlockEntity> near(Vec3 camera, double distance) {
        return VIEWS.keySet().stream().filter(storm -> storm.getBlockPos().closerToCenterThan(camera, distance)).toList();
    }

    /** The storm's streams, as they are in this frame. */
    static StreamShape streams(EddyHeartBlockEntity storm) {
        return STREAMS.computeIfAbsent(storm, s -> new StreamShape(s.getBlockPos())).update(storm, clock);
    }

    static StormView view(EddyHeartBlockEntity storm) {
        return VIEWS.get(storm);
    }

    /** Whether storms must be drawn by {@link PlainStorm}. */
    static boolean plain() {
        return enabled && broken;
    }

    /** Seconds that storms have been moving. */
    static double clock() {
        return clock;
    }

    /** The storm's view, worked out for this frame; null if it must not be drawn. */
    static StormView updated(EddyHeartBlockEntity storm) {
        if (!enabled || broken) {
            return null;
        }
        try {
            return update(storm);
        } catch (RuntimeException e) {
            broken = true;
            Thaumation.LOG.error("Storms will be smaller and drawn the plain way: the graphics card could not draw them", e);
            return null;
        }
    }

    private static StormView update(EddyHeartBlockEntity storm) {
        if (gpu == null) {
            gpu = new Gpu();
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
