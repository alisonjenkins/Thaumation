package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.SplittableRandom;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL33C;
import thaumation.block.EddyHeartBlockEntity;

/** What one storm shows on this client, and its buffers on the graphics card. */
final class StormView {
    /** Seconds an item takes to grow in or shrink away. */
    private static final float DISSOLVE = 1.6F;
    private static final float FOREVER = 1e9F;
    private static final int TABLE_FLOATS = 8;
    private static final int MOTION_BYTES = 32;
    private static final int ROOM_CELLS = 64 * 32;
    private static final float OPEN = 80;
    private static final int LIGHTS = 12;
    private static final int LIGHT_STEP = 2;

    /** A run of finished vertices that one draw call handles. */
    record Batch(RenderType layer, int firstQuad, int quads) {
    }

    private static final class Shown {
        final Kind kind;
        ItemStack stack;
        float appears;
        float vanishes = FOREVER;

        Shown(Kind kind, ItemStack stack, float appears) {
            this.kind = kind;
            this.stack = stack;
            this.appears = appears;
        }
    }

    private final BlockPos pos;
    private final SplittableRandom random;

    private final Map<Integer, Shown> byId = new HashMap<>();
    private final Int2ObjectOpenHashMap<Shown> byKind = new Int2ObjectOpenHashMap<>();
    private final List<Shown> leaving = new ArrayList<>();
    private final Queue<Map.Entry<Integer, ItemStack>> waiting = new ArrayDeque<>();
    /** When items appeared that wait to be captured again, so that they don't fade in a second time. */
    private final Map<Integer, Float> appeared = new HashMap<>();
    private int revision = -1;
    private int generation = -1;

    private double time;
    private long frame = -1;
    private Vec3 camera = Vec3.ZERO;
    private float grow = 7;
    private float tall = 9;
    private final float[] lights = new float[LIGHTS * 2];

    private final GpuBuffer table = new GpuBuffer(GL33C.GL_DYNAMIC_DRAW);
    private final GpuBuffer room = new GpuBuffer(GL33C.GL_DYNAMIC_DRAW);
    private final GpuBuffer motion = new GpuBuffer(GL33C.GL_DYNAMIC_COPY);
    private final GpuBuffer finished = new GpuBuffer(GL33C.GL_DYNAMIC_COPY);
    private final Map<VertexFormat, Integer> drawArrays = new IdentityHashMap<>();
    private int tableArray;
    private int vertexArray;
    private int vertexArrayVersion = -1;

    private boolean changed = true;
    private int kindSlots;
    private int[] firsts = {};
    private int[] counts = {};
    private List<Batch> batches = List.of();
    private int quads;

    StormView(BlockPos pos) {
        this.pos = pos.immutable();
        this.random = new SplittableRandom(pos.asLong() * 0x9E3779B97F4A7C15L);
    }

    Collection<Batch> batches() {
        return batches;
    }

    int quads() {
        return quads;
    }

    int items() {
        return byKind.size();
    }

    int waiting() {
        return waiting.size();
    }

    Vec3 camera() {
        return camera;
    }

    AABB bounds() {
        double radius = (1.9 + 1.35 * grow * 1.25) * 1.4 * .5 + 2;
        double height = (tall + 6) * .5 + 1;
        double x = pos.getX() + .5;
        double z = pos.getZ() + .5;
        return new AABB(x - radius, pos.getY(), z - radius, x + radius, pos.getY() + height, z + radius);
    }

    /** Works out where everything is, once for each frame however often the storm is drawn in it. */
    void update(Gpu gpu, EddyHeartBlockEntity storm, long frame, double seconds, Vec3 mainCamera, long captureUntil) {
        if (this.frame == frame) {
            return;
        }
        this.frame = frame;
        time += seconds;
        camera = mainCamera;
        follow(gpu.arena(), storm);
        capture(gpu.arena(), storm.getLevel(), captureUntil);
        retire();
        resize(seconds);
        if (changed) {
            changed = false;
            plan(gpu.arena());
        }
        if (quads > 0) {
            light(storm.getLevel());
            run(gpu);
        }
    }

    private float now() {
        return (float) time;
    }

    private void follow(Arena arena, EddyHeartBlockEntity storm) {
        if (generation != arena.generation()) {
            generation = arena.generation();
            revision = -1;
            byId.forEach((id, shown) -> appeared.put(id, shown.appears));
            byId.clear();
            byKind.clear();
            leaving.clear();
            changed = true;
        }
        if (revision == storm.shownRevision()) {
            return;
        }
        revision = storm.shownRevision();
        Map<Integer, ItemStack> target = storm.shown();
        byId.entrySet().removeIf(e -> {
            if (target.get(e.getKey()) == e.getValue().stack) {
                return false;
            }
            Shown gone = e.getValue();
            gone.vanishes = now() + DISSOLVE;
            leaving.add(gone);
            changed = true;
            return true;
        });
        appeared.keySet().retainAll(target.keySet());
        waiting.clear();
        target.forEach((id, stack) -> {
            if (!byId.containsKey(id)) {
                waiting.add(Map.entry(id, stack));
            }
        });
    }

    private void capture(Arena arena, Level level, long until) {
        while (!waiting.isEmpty() && System.nanoTime() < until) {
            Map.Entry<Integer, ItemStack> next = waiting.remove();
            Kind kind = arena.kind(next.getValue(), level);
            Shown back = byKind.get(kind.index());
            if (back != null && leaving.remove(back)) {
                back.vanishes = FOREVER;
                back.stack = next.getValue();
                byId.put(next.getKey(), back);
            } else {
                Float before = appeared.remove(next.getKey());
                float appears = before != null ? before : now() + (float) random.nextDouble() * .8F;
                Shown shown = new Shown(kind, next.getValue(), appears);
                byId.put(next.getKey(), shown);
                byKind.put(kind.index(), shown);
            }
            changed = true;
        }
    }

    private void retire() {
        if (leaving.isEmpty()) {
            return;
        }
        changed |= leaving.removeIf(shown -> {
            if (shown.vanishes > now()) {
                return false;
            }
            byKind.remove(shown.kind.index());
            return true;
        });
    }

    private void resize(double seconds) {
        double crowd = Math.pow(byId.size(), .36);
        float ease = 1 - (float) Math.exp(-seconds * 1.5);
        grow += (float) (Math.min(22, 5 + crowd * .33) - grow) * ease;
        tall += (float) (Math.min(30, 7 + crowd * .42) - tall) * ease;
    }

    /** Lays out the draw calls and uploads the table of items; only when the set of items changes. */
    private void plan(Arena arena) {
        List<Shown> order = new ArrayList<>(byKind.values());
        order.sort(Comparator.comparingInt(s -> s.kind.index()));
        kindSlots = order.isEmpty() ? 0 : order.get(order.size() - 1).kind.index() + 1;

        float[] rows = new float[kindSlots * TABLE_FLOATS];
        Map<RenderType, List<Kind.Part>> layers = new LinkedHashMap<>();
        for (Shown shown : order) {
            int at = shown.kind.index() * TABLE_FLOATS;
            SplittableRandom own = new SplittableRandom(pos.asLong() * 31 + shown.kind.index() * 0x9E3779B97F4A7C15L);
            rows[at] = (float) (own.nextDouble() * Math.PI * 2);
            rows[at + 1] = (float) Math.pow(own.nextDouble(), .62);
            rows[at + 2] = (float) own.nextDouble();
            rows[at + 3] = (float) own.nextDouble();
            rows[at + 4] = shown.appears;
            rows[at + 5] = shown.vanishes;
            rows[at + 6] = 1;
            for (Kind.Part part : shown.kind.parts()) {
                layers.computeIfAbsent(part.layer(), k -> new ArrayList<>()).add(part);
            }
        }

        List<RenderType> sorted = new ArrayList<>(layers.keySet());
        sorted.sort(Comparator.comparing(Capture::isGlint).thenComparing(RenderType::sortOnUpload));
        IntArrayList first = new IntArrayList();
        IntArrayList count = new IntArrayList();
        List<Batch> plan = new ArrayList<>();
        int done = 0;
        for (RenderType layer : sorted) {
            int start = done;
            for (Kind.Part part : layers.get(layer)) {
                int last = first.size() - 1;
                if (last >= 0 && first.getInt(last) + count.getInt(last) == part.first()) {
                    count.set(last, count.getInt(last) + part.count());
                } else {
                    first.add(part.first());
                    count.add(part.count());
                }
                done += part.count();
            }
            plan.add(new Batch(layer, start / 4, (done - start) / 4));
        }
        firsts = first.toIntArray();
        counts = count.toIntArray();
        batches = plan;
        quads = done / 4;
        if (quads == 0) {
            return;
        }

        if (table.reserve((long) rows.length * 4, false) || tableArray == 0) {
            tableArray = fresh(tableArray);
            GlStateManager._glBindBuffer(GL33C.GL_ARRAY_BUFFER, table.id());
            for (int i = 0; i < 2; i++) {
                GL33C.glEnableVertexAttribArray(i);
                GL33C.glVertexAttribPointer(i, 4, GL33C.GL_FLOAT, false, TABLE_FLOATS * 4, i * 16L);
            }
        }
        table.write(0, rows);
        motion.reserve((long) kindSlots * MOTION_BYTES, false);
        if (finished.reserve((long) done * Layout.STRIDE, false)) {
            drawArrays.values().forEach(GlStateManager::_glDeleteVertexArrays);
            drawArrays.clear();
        }
        if (vertexArrayVersion != arena.buffer().version()) {
            vertexArrayVersion = arena.buffer().version();
            vertexArray = fresh(vertexArray);
            Gpu.attachCaptured(arena.buffer().id());
        }
        if (room.reserve(ROOM_CELLS * 2 * 4, false)) {
            float[] open = new float[ROOM_CELLS * 2];
            Arrays.fill(open, OPEN);
            room.write(0, open);
        }
    }

    private static int fresh(int old) {
        if (old != 0) {
            GlStateManager._glDeleteVertexArrays(old);
        }
        int array = GlStateManager._glGenVertexArrays();
        GlStateManager._glBindVertexArray(array);
        return array;
    }

    /** Light is read along the core, so a tall storm is not lit all over by the light at its foot. */
    private void light(Level level) {
        int last = 0;
        for (int i = 0; i < LIGHTS; i++) {
            BlockPos at = pos.above(1 + i * LIGHT_STEP);
            if (i == 0 || !level.getBlockState(at).isSolidRender(level, at)) {
                last = LevelRenderer.getLightColor(level, at);
            }
            lights[i * 2] = last & 0xFFFF;
            lights[i * 2 + 1] = last >>> 16;
        }
    }

    private void run(Gpu gpu) {
        GlStateManager._activeTexture(GL33C.GL_TEXTURE0);
        GL33C.glEnable(GL33C.GL_RASTERIZER_DISCARD);

        Program mover = gpu.mover();
        mover.use();
        mover.set("t", now());
        mover.set("grow", grow);
        mover.set("tall", tall);
        mover.set("roof", OPEN);
        mover.set("hoop", OPEN);
        mover.set("itemScale", 1);
        mover.set("roomMix", 0);
        mover.set("lightStep", LIGHT_STEP);
        GL33C.glUniform2fv(mover.uniform("light"), lights);
        room.bindTexture(GL33C.GL_R32F);
        GlStateManager._glBindVertexArray(tableArray);
        GL33C.glBindBufferBase(GL33C.GL_TRANSFORM_FEEDBACK_BUFFER, 0, motion.id());
        GL33C.glBeginTransformFeedback(GL33C.GL_POINTS);
        GL33C.glDrawArrays(GL33C.GL_POINTS, 0, kindSlots);
        GL33C.glEndTransformFeedback();

        Program shaper = gpu.shaper();
        shaper.use();
        GL33C.glUniform3f(shaper.uniform("base"), (float) (pos.getX() + .5 - camera.x), (float) (pos.getY() - camera.y),
                (float) (pos.getZ() + .5 - camera.z));
        GL33C.glBindBufferBase(GL33C.GL_TRANSFORM_FEEDBACK_BUFFER, 0, finished.id());
        motion.bindTexture(GL33C.GL_RGBA32F);
        GlStateManager._glBindVertexArray(vertexArray);
        GL33C.glBeginTransformFeedback(GL33C.GL_POINTS);
        GL33C.glMultiDrawArrays(GL33C.GL_POINTS, firsts, counts);
        GL33C.glEndTransformFeedback();

        GL33C.glBindBufferBase(GL33C.GL_TRANSFORM_FEEDBACK_BUFFER, 0, 0);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_BUFFER, 0);
        GL33C.glDisable(GL33C.GL_RASTERIZER_DISCARD);
    }

    /** Binds a vertex array that feeds the finished vertices to shaders of this format. */
    void bind(VertexFormat format) {
        Integer array = drawArrays.get(format);
        if (array != null) {
            GlStateManager._glBindVertexArray(array);
            return;
        }
        drawArrays.put(format, fresh(0));
        Layout.attach(format, finished.id());
    }

    void free() {
        table.free();
        room.free();
        motion.free();
        finished.free();
        drawArrays.values().forEach(GlStateManager::_glDeleteVertexArrays);
        drawArrays.clear();
        for (int array : new int[] {tableArray, vertexArray}) {
            if (array != 0) {
                GlStateManager._glDeleteVertexArrays(array);
            }
        }
    }
}
