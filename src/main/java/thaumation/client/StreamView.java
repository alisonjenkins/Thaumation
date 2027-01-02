package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL33C;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;

/** The streams of one storm on the graphics card: ribbons wound from their paths, and the things that travel on them. */
final class StreamView {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/stream.png");
    private static final int VERTEX_FLOATS = 16;
    private static final int TEXEL = 4;
    private static final int TUBE = 0;
    private static final int STRANDS = 3;
    private static final int SPECK = 4;
    private static final int SPECKS = 14;
    private static final int WAKE = 5;
    private static final int WAKE_SPECKS = 9;
    private static final float[][] CORNERS = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};

    private record Run(Kind.Part part, int slot, int times) {
    }

    private final Drawn ribbons = new Drawn();
    private final Drawn wakes = new Drawn();
    private final Drawn items = new Drawn();
    private final GpuBuffer shape = new GpuBuffer(GL33C.GL_DYNAMIC_DRAW);
    private final GpuBuffer data = new GpuBuffer(GL33C.GL_STREAM_DRAW);
    private final Map<ItemKey, Kind> kinds = new HashMap<>();
    private final List<Run> runs = new ArrayList<>();
    private int shapeArray;
    private int revision = -1;
    private int generation = -1;
    private int vertices;
    private RenderType layer;
    private long ids;

    List<Drawn> lights() {
        return List.of(ribbons, wakes);
    }

    Drawn items() {
        return items;
    }

    void update(Gpu gpu, StreamShape streams, BlockPos heart, Level level, float time, float partialTick, Vec3 camera, long captureUntil) {
        Arena arena = gpu.arena();
        boolean fresh = generation != arena.generation() || layer != Glow.layer(TEXTURE);
        if (fresh) {
            generation = arena.generation();
            layer = Glow.layer(TEXTURE);
            ids = ShaderPack.ids();
            kinds.clear();
        }
        if (fresh || revision != streams.revision()) {
            revision = streams.revision();
            wind(streams);
        }
        List<StreamShape.Item> shown = sorted(arena, streams, level, captureUntil);
        if (vertices == 0 && shown.isEmpty()) {
            items.plan(List.of(), 0);
            wakes.plan(List.of(), 0);
            return;
        }
        int lines = streams.lines().size();
        upload(streams, shown, heart, level, partialTick);
        int sparks = shown.size() * WAKE_SPECKS;
        wakes.plan(sparks == 0 ? List.of() : List.of(new Drawn.Batch(layer, 0, sparks, true)), sparks);
        run(gpu, lines, shown.size(), heart, time, camera);
    }

    private List<StreamShape.Item> sorted(Arena arena, StreamShape streams, Level level, long captureUntil) {
        Map<Kind, List<StreamShape.Item>> groups = new HashMap<>();
        for (StreamShape.Item item : streams.items()) {
            ItemKey key = ItemKey.of(item.stack);
            Kind kind = kinds.get(key);
            if (kind == null && System.nanoTime() < captureUntil) {
                kind = arena.kind(item.stack, level);
                kinds.put(key, kind);
            }
            if (kind != null) {
                groups.computeIfAbsent(kind, k -> new ArrayList<>()).add(item);
            }
        }
        List<StreamShape.Item> order = new ArrayList<>();
        runs.clear();
        groups.forEach((kind, group) -> {
            for (Kind.Part part : kind.parts()) {
                runs.add(new Run(part, streams.lines().size() + order.size(), group.size()));
            }
            order.addAll(group);
        });
        runs.sort(Comparator.comparing((Run run) -> Capture.isGlint(run.part.layer())).thenComparing(run -> run.part.layer().sortOnUpload())
                .thenComparing(run -> System.identityHashCode(run.part.layer())));
        List<Drawn.Batch> batches = new ArrayList<>();
        int quads = 0;
        for (int i = 0; i < runs.size();) {
            RenderType type = runs.get(i).part.layer();
            int first = quads;
            for (; i < runs.size() && runs.get(i).part.layer() == type; i++) {
                quads += runs.get(i).part.count() / 4 * runs.get(i).times;
            }
            batches.add(new Drawn.Batch(type, first, quads - first));
        }
        items.plan(batches, quads);
        return order;
    }

    private void upload(StreamShape streams, List<StreamShape.Item> shown, BlockPos heart, Level level, float partialTick) {
        int lines = streams.lines().size();
        float[] rows = new float[(lines * 2 + shown.size() * 3) * TEXEL];
        int at = 0;
        for (StreamShape.Line line : streams.lines()) {
            int light = LevelRenderer.getLightColor(level, line.a);
            int lit = Glow.lit(Glow.day(level, light, partialTick), light);
            rows[at++] = line.red;
            rows[at++] = line.green;
            rows[at++] = line.blue;
            rows[at++] = line.busy;
            rows[at++] = line.curve.length();
            rows[at++] = line.open ? 1 : 0.35F;
            rows[at++] = lit & 0xFFFF;
            rows[at++] = lit >>> 16;
        }
        for (StreamShape.Item item : shown) {
            rows[at++] = item.at.x - 0.5F;
            rows[at++] = item.at.y;
            rows[at++] = item.at.z - 0.5F;
            rows[at++] = item.size;
            rows[at++] = (float) Math.cos(item.turn);
            rows[at++] = (float) Math.sin(item.turn);
            rows[at++] = item.light & 0xFFFF;
            rows[at++] = item.light >>> 16;
        }
        for (StreamShape.Item item : shown) {
            rows[at++] = item.heading.x;
            rows[at++] = item.heading.y;
            rows[at++] = item.heading.z;
            rows[at++] = item.colour;
        }
        data.reserve(rows.length * 4L, false);
        data.write(0, rows);
    }

    /** Lays out the quads of every line once; the graphics card winds and moves them in each frame. */
    private void wind(StreamShape streams) {
        List<float[]> out = new ArrayList<>();
        for (int n = 0; n < streams.lines().size(); n++) {
            strand(streams.lines().get(n).curve, n, TUBE, out);
        }
        int veil = out.size() / 4;
        for (int n = 0; n < streams.lines().size(); n++) {
            StreamCurve curve = streams.lines().get(n).curve;
            for (int strand = TUBE + 1; strand <= STRANDS; strand++) {
                strand(curve, n, strand, out);
            }
            int specks = (int) (curve.length() * SPECKS);
            for (int i = 0; i < specks; i++) {
                float seed = (i * 0.618034F + n * 0.37F) % 1;
                for (float[] corner : CORNERS) {
                    out.add(vertex(curve, (int) ((i + 0.5F) / specks * (curve.at.length - 1)), n, SPECK, corner[0], corner[1], seed, i % 3));
                }
            }
        }
        vertices = out.size();
        StreamCurve none = new StreamCurve(new Vector3f(), false, new Vector3f(1, 0, 0), false);
        for (int i = 0; i < WAKE_SPECKS; i++) {
            for (float[] corner : CORNERS) {
                out.add(vertex(none, 0, 0, WAKE, corner[0], corner[1], i, 0));
            }
        }
        float[] all = new float[out.size() * VERTEX_FLOATS];
        for (int i = 0; i < out.size(); i++) {
            System.arraycopy(out.get(i), 0, all, i * VERTEX_FLOATS, VERTEX_FLOATS);
        }
        if (shape.reserve(all.length * 4L, false) || shapeArray == 0) {
            shapeArray = Gpu.freshArray(shapeArray);
            GlStateManager._glBindBuffer(GL33C.GL_ARRAY_BUFFER, shape.id());
            for (int i = 0; i < 4; i++) {
                GL33C.glEnableVertexAttribArray(i);
                GL33C.glVertexAttribPointer(i, 4, GL33C.GL_FLOAT, false, VERTEX_FLOATS * 4, i * 16L);
            }
            Gpu.releaseArray();
        }
        shape.write(0, all);
        int quads = vertices / 4;
        // Only the ribbons leave depth: a veil that did would cut away glass and signs behind it, and with no depth
        // at all Complementary paints its clouds over the stream.
        ribbons.plan(quads == 0 ? List.of()
                : List.of(new Drawn.Batch(layer, 0, veil, true), new Drawn.Batch(layer, veil, quads - veil)), quads);
    }

    private static void strand(StreamCurve curve, int line, int strand, List<float[]> out) {
        for (int i = 0; i < curve.at.length - 1; i++) {
            for (float[] corner : CORNERS) {
                out.add(vertex(curve, corner[0] < 0 ? i : i + 1, line, strand, corner[1], 0, 0, 0));
            }
        }
    }

    private static float[] vertex(StreamCurve curve, int i, int line, int kind, float side, float up, float seed, float way) {
        Vector3f at = curve.at[i];
        Vector3f along = curve.along[i];
        Vector3f across = curve.across[i];
        return new float[] {at.x - 0.5F, at.y, at.z - 0.5F, curve.far[i], along.x, along.y, along.z, line,
                across.x, across.y, across.z, kind, side, up, seed, way};
    }

    private void run(Gpu gpu, int lines, int count, BlockPos heart, float time, Vec3 camera) {
        GlStateManager._activeTexture(GL33C.GL_TEXTURE0);
        GL33C.glEnable(GL33C.GL_RASTERIZER_DISCARD);
        float x = (float) (heart.getX() + 0.5 - camera.x);
        float y = (float) (heart.getY() - camera.y);
        float z = (float) (heart.getZ() + 0.5 - camera.z);

        Program weaver = gpu.weaver();
        weaver.use();
        GL33C.glUniform3f(weaver.uniform("base"), x, y, z);
        weaver.set("t", time);
        GL33C.glUniform1i(weaver.uniform("items"), lines * 2);
        GL33C.glUniform1i(weaver.uniform("solid"), ribbons.blends() ? 0 : 1);
        GL33C.glUniform1i(weaver.uniform("wakes"), (lines + count) * 2);
        GL33C.glUniform2ui(weaver.uniform("ids"), (int) ids, (int) (ids >>> 32));
        data.bindTexture(GL33C.GL_RGBA32F);
        GlStateManager._glBindVertexArray(shapeArray);
        if (vertices > 0) {
            begin(ribbons);
            GL33C.glDrawArrays(GL33C.GL_POINTS, 0, vertices);
            GL33C.glEndTransformFeedback();
        }
        if (count > 0) {
            begin(wakes);
            GL33C.glDrawArraysInstanced(GL33C.GL_POINTS, vertices, WAKE_SPECKS * 4, count);
            GL33C.glEndTransformFeedback();

            Program shaper = gpu.shaper();
            shaper.use();
            GL33C.glUniform3f(shaper.uniform("base"), x, y, z);
            gpu.bindCaptured();
            begin(items);
            for (Run run : runs) {
                GL33C.glUniform1i(shaper.uniform("slot"), run.slot);
                GL33C.glDrawArraysInstanced(GL33C.GL_POINTS, run.part.first(), run.part.count(), run.times);
            }
            GL33C.glEndTransformFeedback();
        }
        Gpu.endCapture();
    }

    private static void begin(Drawn into) {
        GL33C.glBindBufferBase(GL33C.GL_TRANSFORM_FEEDBACK_BUFFER, 0, into.buffer());
        GL33C.glBeginTransformFeedback(GL33C.GL_POINTS);
    }

    void free() {
        ribbons.free();
        wakes.free();
        items.free();
        shape.free();
        data.free();
        if (shapeArray != 0) {
            GlStateManager._glDeleteVertexArrays(shapeArray);
        }
    }
}
