package visstormdev;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.opengl.GL11C;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays a script of steps in the real game, one per line, then quits. Started with
 * {@code -Dvisstorm.script=FILE -Dvisstorm.out=FOLDER}; see {@link #step} for the steps.
 */
@Mod(value = "visstormdev", dist = Dist.CLIENT)
public final class Driver {
    private static final Logger LOG = LoggerFactory.getLogger("visstormdev");
    private static final long STEP_TIMEOUT_NANOS = 120_000_000_000L;

    private final Minecraft mc = Minecraft.getInstance();
    private final ConcurrentLinkedQueue<Runnable> jobs = new ConcurrentLinkedQueue<>();
    private final Path out = Path.of(System.getProperty("visstorm.out", "."));
    private final Bench bench = new Bench();
    private volatile long frames;
    private volatile int failures;

    private long lastFrame;

    public Driver() {
        String script = System.getProperty("visstorm.script");
        if (script == null) {
            return;
        }
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            for (Runnable job; (job = jobs.poll()) != null;) {
                job.run();
            }
        });
        NeoForge.EVENT_BUS.register(Naive.class);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> bench.frameStart());
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
            bench.frameEnd();
            long now = System.nanoTime();
            if (now - lastFrame > 500_000_000 && frames > 0) {
                LOG.info("SCRIPT slow frame, {} ms", (now - lastFrame) / 1_000_000);
            }
            lastFrame = now;
            checkGl();
            frames++;
        });
        Thread player = new Thread(() -> play(Path.of(script)), "visstorm-script");
        player.setDaemon(true);
        player.start();
    }

    private void play(Path script) {
        try {
            Files.createDirectories(out);
            until("title screen", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
            onGame(() -> LOG.info("SCRIPT GL_RENDERER {} / {}", GL11C.glGetString(GL11C.GL_RENDERER), GL11C.glGetString(GL11C.GL_VERSION)));
            for (String line : Files.readAllLines(script)) {
                String step = line.strip();
                if (!step.isEmpty() && !step.startsWith("#")) {
                    LOG.info("SCRIPT > {}", step);
                    step(step.split(" ", 2)[0], step.contains(" ") ? step.split(" ", 2)[1] : "");
                }
            }
        } catch (Throwable t) {
            LOG.error("SCRIPT failed", t);
            failures++;
        }
        LOG.info("SCRIPT done, {} failures", failures);
        jobs.add(() -> {
            leave();
            mc.stop();
        });
    }

    private void step(String name, String args) throws Exception {
        String[] a = args.split(" ");
        switch (name) {
            case "world" -> {
                jobs.add(() -> enter(a[0]));
                until("world", () -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null);
                frames(20);
            }
            case "leave" -> {
                onGame(this::leave);
                until("no world", () -> mc.level == null);
                frames(20);
            }
            case "cmd" -> command(args);
            // x y z yaw pitch
            case "look" -> command("tp @a " + args);
            case "frames" -> frames(Integer.parseInt(a[0]));
            case "sleep" -> Thread.sleep((long) (Double.parseDouble(a[0]) * 1000));
            case "shot" -> onGame(() -> shot(a[0]));
            case "resize" -> {
                onGame(() -> mc.getWindow().setWindowed(Integer.parseInt(a[0]), Integer.parseInt(a[1])));
                frames(20);
            }
            case "reload" -> {
                CompletableFuture<Void> done = new CompletableFuture<>();
                onGame(() -> mc.reloadResourcePacks().whenComplete((v, t) -> done.complete(null)));
                done.join();
                until("reload", () -> mc.getOverlay() == null);
            }
            // label seconds
            case "bench" -> {
                onGame(() -> bench.start(a[0]));
                Thread.sleep((long) (Double.parseDouble(a[1]) * 1000));
                onGame(() -> bench.finish(out.resolve("bench.csv")));
            }
            case "set" -> onGame(() -> StormHooks.set(a[0], a[1]));
            case "note" -> onGame(() -> LOG.info("SCRIPT note {}", StormHooks.describe()));
            default -> throw new IllegalArgumentException("unknown step " + name);
        }
    }

    private void enter(String name) {
        mc.options.hideGui = true;
        if (mc.getLevelSource().levelExists(name)) {
            mc.createWorldOpenFlows().openWorld(name, () -> LOG.error("SCRIPT could not open {}", name));
            return;
        }
        GameRules rules = new GameRules();
        for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING)) {
            rules.getRule(rule).set(false, null);
        }
        mc.createWorldOpenFlows().createFreshLevel(name,
                new LevelSettings(name, GameType.SPECTATOR, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(1, false, false),
                r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                null);
    }

    private void leave() {
        if (mc.level != null) {
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        }
    }

    private void command(String command) throws Exception {
        MinecraftServer server = mc.getSingleplayerServer();
        server.submit(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command)).get();
        frames(3);
    }

    private void shot(String name) {
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(out.resolve(name + ".png"));
        } catch (IOException e) {
            throw new IllegalStateException("saving " + name, e);
        }
    }

    private void checkGl() {
        for (int error; (error = GL11C.glGetError()) != 0;) {
            LOG.error(String.format(Locale.ROOT, "SCRIPT GL error 0x%x in frame %d", error, frames));
            failures++;
        }
    }

    private void onGame(Runnable job) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        jobs.add(() -> {
            try {
                RenderSystem.assertOnRenderThread();
                job.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        done.join();
    }

    private void frames(int n) throws Exception {
        long target = frames + n;
        until(n + " frames", () -> frames >= target);
    }

    private static void until(String what, BooleanSupplier done) throws Exception {
        long deadline = System.nanoTime() + STEP_TIMEOUT_NANOS;
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("timed out waiting for " + what);
            }
            Thread.sleep(5);
        }
    }
}
