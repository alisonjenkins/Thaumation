package thaumationdev;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.world.Difficulty;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.opengl.GL11C;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import thaumation.ClientConfig;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.storage.StormState;

/**
 * Plays a script of steps in the real game, one per line, then quits. Started with
 * {@code -Dthaumation.script=FILE -Dthaumation.out=FOLDER}; see {@link #step} for the steps.
 */
@Mod(value = "thaumationdev", dist = Dist.CLIENT)
public final class Driver {
    private static final Logger LOG = LoggerFactory.getLogger("thaumationdev");
    private static final long STEP_TIMEOUT_NANOS = 120_000_000_000L;

    private final Minecraft mc = Minecraft.getInstance();
    private final ConcurrentLinkedQueue<Runnable> jobs = new ConcurrentLinkedQueue<>();
    private final Path out = Path.of(System.getProperty("thaumation.out", "."));
    private final Bench bench = new Bench();
    private final ServerTicks serverTicks = new ServerTicks();
    private final Hands hands = new Hands();
    private volatile long frames;
    private volatile int failures;

    private long lastFrame;

    public Driver(IEventBus bus) {
        String script = System.getProperty("thaumation.script");
        if (script == null) {
            return;
        }
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            for (Runnable job; (job = jobs.poll()) != null;) {
                job.run();
            }
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(Thaumation.EDDY_HEART_ENTITY.get(), context -> new Naive()));
        NeoForge.EVENT_BUS.addListener(Naive::castShadows);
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
        Thread player = new Thread(() -> play(Path.of(script)), "thaumation-script");
        player.setDaemon(true);
        player.start();
    }

    /** {@code include FILE} plays another script of the same folder first. */
    private void steps(Path script) throws Exception {
        for (String line : Files.readAllLines(script)) {
            String step = line.strip();
            if (step.startsWith("include ")) {
                steps(script.resolveSibling(step.substring(8)));
            } else if (!step.isEmpty() && !step.startsWith("#")) {
                LOG.info("SCRIPT > {}", step);
                step(step.split(" ", 2)[0], step.contains(" ") ? step.split(" ", 2)[1] : "");
            }
        }
    }

    private void play(Path script) {
        try {
            Files.createDirectories(out);
            until("title screen", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
            onGame(() -> LOG.info("SCRIPT GL_RENDERER {} / {}", GL11C.glGetString(GL11C.GL_RENDERER), GL11C.glGetString(GL11C.GL_VERSION)));
            steps(script);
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
            // name [new]; new throws away what an earlier run left
            case "world" -> {
                jobs.add(() -> enter(a[0], a.length > 1));
                until("world", () -> agreed() && mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null);
                frames(20);
            }
            // host:port; from then on "cmd" is typed by the player, who must be an operator there
            case "join" -> {
                jobs.add(() -> ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(a[0]),
                        new ServerData("script", a[0], ServerData.Type.OTHER), false, null));
                until("server", () -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null);
                frames(20);
            }
            case "leave" -> {
                onGame(this::leave);
                until("no world", () -> mc.level == null);
                frames(20);
            }
            case "cmd" -> command(args);
            // typed by the player: some commands only exist for one
            case "say" -> {
                hands(h -> mc.player.connection.sendCommand(args));
                frames(10);
            }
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
            // off, or the file name of a pack in shaderpacks/; needs Iris
            case "shaders" -> {
                onGame(() -> ShaderPacks.use(args));
                frames(20);
            }
            // label seconds
            case "bench" -> {
                onGame(() -> bench.start(a[0]));
                Thread.sleep((long) (Double.parseDouble(a[1]) * 1000));
                onGame(() -> bench.finish(out.resolve("bench.csv")));
            }
            // x y z item, or item and count, as /give writes them
            case "store" -> store(new BlockPos(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])),
                    args.split(" ", 4)[3]);
            // x y z aspect
            case "engine" -> onServer(level -> Engines.fill(level, Hands.pos(a, 0), a[3]));
            // x y z how-many-to-keep nine-items
            case "recipe" -> onServer(level -> Engines.show(level, Hands.pos(a, 0), Integer.parseInt(a[3]), Arrays.copyOfRange(a, 4, 13)));
            // x y z items...
            case "bring" -> onServer(level -> Breezes.carry(level, Hands.pos(a, 0), false, Arrays.copyOfRange(a, 3, a.length)));
            case "away" -> onServer(level -> Breezes.carry(level, Hands.pos(a, 0), true, Arrays.copyOfRange(a, 3, a.length)));
            // x y z place-in-the-list-of-all-items
            case "fill" -> onServer(level -> Breezes.fill(level, Hands.pos(a, 0), Integer.parseInt(a[3])));
            case "scan" -> onServer(level -> Breezes.time(level, Hands.pos(a, 0)));
            // x y z item count, through the way in that other mods use
            case "stock" -> onServer(level -> Breezes.stock(level, Hands.pos(a, 0), a[3], Integer.parseInt(a[4])));
            // x y z aspect
            case "jar" -> onServer(level -> Flows.jar(level, Hands.pos(a, 0), a[3]));
            // x y z facing sigil amount choices..., an aspect having "@" before it
            case "spout" -> onServer(level -> Flows.spout(level, Hands.pos(a, 0), Arrays.copyOfRange(a, 3, a.length)));
            // x y z, writes what the Spout there waits for
            case "why" -> onServer(level -> Flows.why(level, Hands.pos(a, 0)));
            // x y z x y z ..., each joined to the next
            // crowd x y z: a Heart whose long slow stream draws swords out of ten barrels, for 270 journeys of one sword
            case "crowd" -> onServer(level -> Flows.crowd(level, Hands.pos(a, 0)));
            // count x y z item: how many there are in the storm, on their way and in every container within ten blocks
            case "count" -> onServer(level -> Flows.count(level, Hands.pos(a, 0), a[3]));
            // recipes: writes what every loaded recipe takes and gives to recipes.jsonl, for dev/gains.py
            case "recipes" -> onServer(level -> RecipeLoops.write(level, Minecraft.getInstance().gameDirectory.toPath().resolve("recipes.jsonl")));
            // crash: ends the game at once, without saving, as a power cut does
            case "crash" -> Runtime.getRuntime().halt(1);
            // x y z [runed] [vacuos], a Mooring that is full
            case "mooring" -> onServer(level -> Callings.mooring(level, Hands.pos(a, 0), List.of(a)));
            // teach x y z takes gives stock: what a Spout with a Sigil of Making is shown, see Makings.portions
            case "teach" -> onServer(level -> Makings.teach(level, Hands.pos(a, 0), a[3], a[4], Integer.parseInt(a[5])));
            // ask x y z item amount
            case "ask" -> onServer(level -> Makings.ask(level, Hands.pos(a, 0), a[3], Integer.parseInt(a[4])));
            case "jobs" -> onServer(level -> Makings.jobs(level, Hands.pos(a, 0)));
            case "learn" -> onServer(level -> Makings.learn(level, Hands.pos(a, 0)));
            // x y z rank phase
            case "become" -> onServer(level -> Callings.become(level, Hands.pos(a, 0), a[3], a[4]));
            case "call" -> onServer(level -> Callings.begin(level, Hands.pos(a, 0)));
            // pulls x y z: waits until the storm pulls at a Mooring
            case "pulls" -> awaitPull(Hands.pos(a, 0));
            // answer x y z [times]: touches each Mooring a second after the storm pulls at it, or all of them until it listens
            case "answer" -> {
                for (int i = 0; a.length > 3 ? i < Integer.parseInt(a[3]) : !listening(Hands.pos(a, 0)); i++) {
                    answer(Hands.pos(a, 0));
                }
            }
            // touch x y z times: like answer, but only with what this player sees and holds, so it also works on a server
            case "touch" -> {
                for (int i = 0; i < Integer.parseInt(a[3]); i++) {
                    touch(Hands.pos(a, 0));
                }
            }
            // ticks name seconds: how long the server works on each tick
            case "ticks" -> {
                serverTicks.start(a[0]);
                Thread.sleep((long) (Double.parseDouble(a[1]) * 1000));
                serverTicks.finish();
            }
            case "link" -> onServer(level -> Flows.join(level, a));
            // x y z; "expect same x y z true" then tells whether anything about that block has changed
            case "remember" -> onServer(level -> Breezes.remember(level, Hands.pos(a, 0)));
            // x z; gives the chunk there to a team of nobody, in a game with FTB Chunks
            case "claim" -> {
                command("ftbteams server create strangers");
                onServer(level -> Breezes.claim(level, a[0], a[1]));
            }
            // true|false
            case "calm" -> onGame(() -> ClientConfig.REDUCED_EFFECTS.set(Boolean.parseBoolean(a[0])));
            case "set" -> onGame(() -> StormHooks.set(a[0], a[1]));
            case "note" -> {
                int asked = Naive.asked;
                int shadow = Naive.shadowsWanted;
                long from = frames;
                frames(60);
                LOG.info("SCRIPT note {}, in {} frames drawn {} times, with {} shadow passes for entities", StormHooks.describe(),
                        frames - from, Naive.asked - asked, Naive.shadowsWanted - shadow);
            }
            // x y z
            case "use" -> hands(h -> h.use(Hands.pos(a, 0)));
            case "sneak" -> hands(h -> mc.options.keyShift.setDown(Boolean.parseBoolean(a[0])));
            // seconds; holds the right button, so what is in the hand is used on what the player looks at
            case "hold" -> {
                hands(h -> mc.options.keyUse.setDown(true));
                Thread.sleep((long) (Double.parseDouble(a[0]) * 1000));
                hands(h -> mc.options.keyUse.setDown(false));
            }
            case "hit" -> hands(h -> h.hit(Hands.pos(a, 0)));
            // slot button PICKUP|QUICK_MOVE|THROW...
            case "slot" -> hands(h -> h.slot(Integer.parseInt(a[0]), Integer.parseInt(a[1]), ClickType.valueOf(a[2])));
            case "hud" -> mc.execute(() -> mc.options.hideGui = !Boolean.parseBoolean(a[0]));
            // slot item
            case "put" -> hands(h -> h.put(Integer.parseInt(a[0]), a[1]));
            // x y [button]; without a button only hover
            case "mouse" -> hands(h -> {
                h.point(Double.parseDouble(a[0]), Double.parseDouble(a[1]));
                if (a.length > 2) {
                    h.click(Integer.parseInt(a[2]));
                }
            });
            // a button of the open screen, by a part of its name
            case "press" -> hands(h -> h.press(args));
            case "type" -> hands(h -> h.type(args));
            case "book" -> hands(h -> h.book(a[0]));
            case "entry" -> hands(h -> h.entry(a[0]));
            case "finish" -> hands(Hands::finishStage);
            // entry theory
            case "solve" -> {
                MinecraftServer server = mc.getSingleplayerServer();
                server.submit(() -> Hands.solve(server, a[0], Integer.parseInt(a[1]))).get();
                frames(10);
            }
            // GLFW number: 262 is the right arrow, which turns a page
            case "key" -> hands(h -> h.key(Integer.parseInt(a[0])));
            case "close" -> hands(h -> mc.screen.onClose());
            // see Hands.differs; waits for it to come true
            case "expect" -> expect(a);
            // seconds, then an expectation that takes longer than usual
            case "await" -> expect(Arrays.copyOfRange(a, 1, a.length), Integer.parseInt(a[0]));
            // x y z lunar|lunar-plain-arms|ordinary program|- [item count]...; programs are in the folder lua beside the script
            case "golem" -> onServer(level -> Golems.make(level, a));
            // x y z of the nearest golem
            case "tell" -> onServer(level -> Golems.tell(level, Hands.pos(a, 0)));
            // x y z of a block that may have a seal on top
            case "ground" -> onServer(level -> Golems.ground(level, Hands.pos(a, 0)));
            // number: how many computers with it are there now
            case "computers" -> onServer(level -> LOG.info("SCRIPT computer {}: {} running", a[0], Minds.running(level.getServer(), Integer.parseInt(a[0]))));
            // x y z program: a Lunar Mind on a desk that is already on
            case "desk" -> onServer(level -> Golems.desk(level, Hands.pos(a, 0), a[3]));
            // word: writes it to the file "mode" of every such desk
            case "mode" -> onServer(level -> Golems.mode(level, a[0]));
            // name: what every such desk has written to its file "asked"
            case "asked" -> onServer(level -> Golems.asked(level, a[0]));
            case "pat" -> hands(h -> Golems.touch(Hands.pos(a, 0)));
            default -> throw new IllegalArgumentException("unknown step " + name);
        }
    }

    private interface Act {
        void by(Hands hands) throws Exception;
    }

    /** Then a few frames, so that the server has answered before the next step. */
    private void hands(Act act) throws Exception {
        onGame(() -> {
            try {
                act.by(hands);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        frames(10);
    }

    private void expect(String[] a) throws Exception {
        expect(a, 5);
    }

    private void expect(String[] a, int seconds) throws Exception {
        MinecraftServer server = mc.getSingleplayerServer();
        BlockableEventLoop<?> side = server == null ? mc : server;
        long deadline = System.nanoTime() + seconds * 1_000_000_000L;
        String found;
        while ((found = side.submit(() -> hands.differs(server, a)).get()) != null) {
            if (System.nanoTime() > deadline) {
                LOG.error("SCRIPT expected {} but found {}", String.join(" ", a), found);
                failures++;
                return;
            }
            Thread.sleep(50);
        }
    }

    /** Always true: presses "proceed" when the game asks whether to open a world with other mods' world settings. */
    private boolean agreed() {
        if (mc.screen instanceof ConfirmScreen || mc.screen instanceof BackupConfirmScreen) {
            LOG.info("SCRIPT the game asks: {}", mc.screen.getTitle().getString());
            String yes = mc.screen instanceof ConfirmScreen ? "gui.proceed" : "selectWorld.backupJoinSkipButton";
            jobs.add(() -> mc.screen.children().stream()
                    .filter(c -> c instanceof Button b && b.getMessage().equals(Component.translatable(yes)))
                    .findFirst().ifPresent(b -> ((Button) b).onPress()));
        }
        return true;
    }

    private void enter(String name, boolean anew) {
        mc.options.hideGui = true;
        if (anew && mc.getLevelSource().levelExists(name)) {
            try (var old = mc.getLevelSource().createAccess(name)) {
                old.deleteLevel();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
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
        if (server == null) {
            onGame(() -> mc.player.connection.sendCommand(command));
            frames(20);
            return;
        }
        server.submit(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command)).get();
        frames(3);
    }

    private interface OnServer {
        void run(ServerLevel level) throws Exception;
    }

    private void answer(BlockPos heart) throws Exception {
        boolean[] done = {false};
        while (!done[0]) {
            awaitPull(heart);
            Thread.sleep(1000);
            onServer(level -> done[0] = Callings.answer(level, heart));
        }
    }

    private void touch(BlockPos heart) throws Exception {
        BlockPos mooring = seenPull(heart);
        Thread.sleep(1000);
        hands(h -> h.use(mooring));
        for (int i = 0; i < 50; i++) {
            Thread.sleep(100);
            if (!pullsSeen(heart).contains(mooring)) {
                return;
            }
        }
        throw new IllegalStateException("the Mooring did not feel the wand");
    }

    private BlockPos seenPull(BlockPos heart) throws Exception {
        for (int i = 0; i < 300; i++) {
            List<BlockPos> seen = pullsSeen(heart);
            if (!seen.isEmpty()) {
                return seen.getFirst();
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("no pull was seen");
    }

    private List<BlockPos> pullsSeen(BlockPos heart) throws Exception {
        List<BlockPos> seen = new ArrayList<>();
        hands(h -> {
            if (Minecraft.getInstance().level.getBlockEntity(heart) instanceof EddyHeartBlockEntity storm && storm.sight().now() != null) {
                storm.sight().now().pulls().forEach(pull -> seen.add(pull.mooring()));
            }
        });
        return seen;
    }

    /** Waits until the storm pulls again or listens, so that the last answer is not followed by a wait for nothing. */
    private boolean listening(BlockPos heart) throws Exception {
        boolean[] seen = {false, false};
        for (int i = 0; i < 300 && !seen[0] && !seen[1]; i++) {
            Thread.sleep(100);
            onServer(level -> {
                EddyHeartBlockEntity storm = (EddyHeartBlockEntity) level.getBlockEntity(heart);
                seen[0] = storm.state().phase() == StormState.Phase.WAITING;
                seen[1] = !storm.pulled().isEmpty();
            });
        }
        return seen[0];
    }

    private void awaitPull(BlockPos heart) throws Exception {
        boolean[] pulled = {false};
        for (int i = 0; i < 300 && !pulled[0]; i++) {
            Thread.sleep(100);
            onServer(level -> pulled[0] = !((EddyHeartBlockEntity) level.getBlockEntity(heart)).pulled().isEmpty());
        }
        if (!pulled[0]) {
            throw new IllegalStateException("the storm pulled at nothing");
        }
    }

    private void onServer(OnServer step) throws Exception {
        MinecraftServer server = mc.getSingleplayerServer();
        server.submit(() -> {
            try {
                step.run(server.overworld());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).get();
    }

    private void store(BlockPos pos, String item) throws Exception {
        MinecraftServer server = mc.getSingleplayerServer();
        server.submit(() -> {
            try {
                StringReader reader = new StringReader(item);
                var parsed = new ItemParser(server.registryAccess()).parse(reader);
                reader.skipWhitespace();
                int count = reader.canRead() ? reader.readInt() : 1;
                ItemStack stack = new ItemInput(parsed.item(), parsed.components()).createItemStack(count, false);
                EddyHeartBlockEntity storm = (EddyHeartBlockEntity) server.overworld().getBlockEntity(pos);
                if (!storm.insert(stack).isEmpty()) {
                    throw new IllegalStateException("storm refused " + item);
                }
            } catch (CommandSyntaxException e) {
                throw new IllegalArgumentException(item, e);
            }
        }).get();
        frames(3);
    }

    private void shot(String name) {
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(out.resolve(name + ".png"));
            LOG.info("SCRIPT shot {}: {}", name, StormHooks.describe());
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
                throw new IllegalStateException("timed out waiting for " + what + " at " + Minecraft.getInstance().screen);
            }
            Thread.sleep(5);
        }
    }
}
