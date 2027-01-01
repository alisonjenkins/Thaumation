package thaumation.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** Lets the game draw an item once and keeps the vertices, so any item that draws as an entity does will work. */
final class Capture implements MultiBufferSource {
    /** Ints per captured vertex: position, colour, uv, quad centre, normal, tangent, kind, own light, shader pack ids. */
    static final int INTS = 14;
    /** Largest size of an item in blocks; only oversized modded models reach it. */
    private static final float LARGEST = .6F;

    private static final Map<TextureAtlasSprite, Boolean> SEE_THROUGH = new IdentityHashMap<>();

    private final Map<RenderType, Sink> sinks = new LinkedHashMap<>();
    private boolean glint;
    private int dropped;

    private Capture() {
    }

    /** The vertices by render type; empty if nothing of the item can be drawn this way. */
    static Map<RenderType, IntArrayList> item(ItemStack stack, int kind, Level level) {
        // With a glint the game hides which sprite a face uses, so the glint is taken from a second drawing.
        ItemStack plain = stack.copy();
        plain.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        Capture capture = new Capture();
        capture.draw(plain, level);
        if (stack.hasFoil()) {
            capture.glint = true;
            capture.draw(stack, level);
        }
        return capture.finish(kind);
    }

    /** Glints go over faces already drawn and have no light, shadow or item id of their own. */
    static boolean isGlint(RenderType type) {
        return type.format() == DefaultVertexFormat.POSITION_TEX;
    }

    private void draw(ItemStack stack, Level level) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, 0,
                OverlayTexture.NO_OVERLAY, new PoseStack(), this, level, 0);
    }

    static void forgetSprites() {
        SEE_THROUGH.clear();
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (glint && !isGlint(type)) {
            return new Sink(0);
        }
        boolean usable = (glint || type.format() == DefaultVertexFormat.NEW_ENTITY) && type.mode() == VertexFormat.Mode.QUADS;
        if (!usable) {
            dropped++;
            return new Sink(0);
        }
        return sinks.computeIfAbsent(type, k -> new Sink(ShaderPack.ids()));
    }

    private Map<RenderType, IntArrayList> finish(int kind) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        sinks.values().forEach(s -> s.bounds(min, max));
        Map<RenderType, IntArrayList> out = new LinkedHashMap<>();
        if (min.x > max.x) {
            return out;
        }
        Vector3f middle = min.add(max, new Vector3f()).mul(.5F);
        Vector3f size = max.sub(min, new Vector3f());
        float scale = Math.min(1, LARGEST / Math.max(1e-3F, Math.max(size.x, Math.max(size.y, size.z))));
        sinks.forEach((type, sink) -> {
            if (sink.data.isEmpty()) {
                return;
            }
            sink.finish(middle, scale, kind);
            out.merge(sink.solid ? cheaper(type) : type, sink.data, (a, b) -> {
                a.addAll(b);
                return a;
            });
        });
        return out;
    }

    /** Items use a blended sheet even when no pixel needs blending, and blending costs sorting and shadows. */
    private static RenderType cheaper(RenderType type) {
        boolean sheet = type == Sheets.translucentItemSheet()
                || type == Sheets.translucentCullBlockSheet();
        return sheet ? RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS) : type;
    }

    private static boolean seeThrough(TextureAtlasSprite sprite) {
        return SEE_THROUGH.computeIfAbsent(sprite, s -> {
            NativeImage image = s.contents().getOriginalImage();
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int alpha = image.getPixelRGBA(x, y) >>> 24;
                    if (alpha > 25 && alpha < 250) {
                        return true;
                    }
                }
            }
            return false;
        });
    }

    private static final class Sink implements VertexConsumer {
        final IntArrayList data = new IntArrayList();
        boolean solid = true;
        private final long ids;
        private boolean spriteKnown;
        private int at = -INTS;

        Sink(long ids) {
            this.ids = ids;
        }

        @Override
        public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float r, float g, float b, float a,
                int[] lights, int overlay, boolean readColor) {
            solid &= !seeThrough(quad.getSprite());
            spriteKnown = true;
            VertexConsumer.super.putBulkData(pose, quad, brightness, r, g, b, a, lights, overlay, readColor);
            spriteKnown = false;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            solid &= spriteKnown;
            at += INTS;
            data.size(at + INTS);
            put(0, x);
            put(1, y);
            put(2, z);
            data.set(at + 3, -1);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            solid &= a >= 250;
            data.set(at + 3, r & 255 | (g & 255) << 8 | (b & 255) << 16 | a << 24);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            put(4, u);
            put(5, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            data.set(at + 11, u & 0xFFFF | v << 16);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            data.set(at + 8, pack(x, y, z, 0));
            return this;
        }

        private void put(int field, float value) {
            data.set(at + field, Float.floatToRawIntBits(value));
        }

        private float get(int vertex, int field) {
            return Float.intBitsToFloat(data.getInt(vertex * INTS + field));
        }

        private Vector3f position(int vertex) {
            return new Vector3f(get(vertex, 0), get(vertex, 1), get(vertex, 2));
        }

        void bounds(Vector3f min, Vector3f max) {
            for (int v = 0; v < data.size() / INTS; v++) {
                Vector3f p = position(v);
                min.min(p);
                max.max(p);
            }
        }

        void finish(Vector3f middle, float scale, int kind) {
            int quads = data.size() / INTS / 4;
            data.size(quads * 4 * INTS);
            for (int q = 0; q < quads; q++) {
                int first = q * 4;
                int tangent = tangent(first);
                float u = 0;
                float v = 0;
                for (int i = first; i < first + 4; i++) {
                    u += get(i, 4) / 4;
                    v += get(i, 5) / 4;
                }
                for (int i = first; i < first + 4; i++) {
                    Vector3f p = position(i).sub(middle).mul(scale);
                    at = i * INTS;
                    put(0, p.x);
                    put(1, p.y);
                    put(2, p.z);
                    put(6, u);
                    put(7, v);
                    data.set(at + 9, tangent);
                    data.set(at + 10, kind);
                    data.set(at + 12, (int) ids);
                    data.set(at + 13, (int) (ids >>> 32));
                }
            }
            if (!solid) {
                innerFirst(quads);
            }
        }

        /** Blended faces hide what is drawn after them, like a slime block's core behind its skin. */
        private void innerFirst(int quads) {
            int[] all = data.toIntArray();
            float[] depth = new float[quads];
            Integer[] order = new Integer[quads];
            for (int q = 0; q < quads; q++) {
                Vector3f a = position(q * 4);
                Vector3f across = position(q * 4 + 2).sub(a);
                Vector3f normal = position(q * 4 + 1).sub(a).cross(across);
                depth[q] = normal.lengthSquared() < 1e-12F ? 0 : Math.abs(normal.normalize().dot(a));
                order[q] = q;
            }
            Arrays.sort(order, Comparator.comparingDouble(q -> depth[q]));
            data.clear();
            for (int q : order) {
                data.addElements(data.size(), all, q * 4 * INTS, 4 * INTS);
            }
        }

        /** The direction of growing u, which shader packs need for normal maps; w tells which way v grows. */
        private int tangent(int first) {
            Vector3f origin = position(first);
            Vector3f a = position(first + 1).sub(origin);
            Vector3f b = position(first + 2).sub(origin);
            float au = get(first + 1, 4) - get(first, 4);
            float av = get(first + 1, 5) - get(first, 5);
            float bu = get(first + 2, 4) - get(first, 4);
            float bv = get(first + 2, 5) - get(first, 5);
            float det = au * bv - bu * av;
            float f = det == 0 ? 1 : 1 / det;
            Vector3f t = new Vector3f(a).mul(bv).sub(new Vector3f(b).mul(av)).mul(f);
            Vector3f bi = new Vector3f(b).mul(au).sub(new Vector3f(a).mul(bu)).mul(f);
            if (t.lengthSquared() < 1e-12F) {
                return pack(1, 0, 0, 1);
            }
            t.normalize();
            int n = data.getInt(first * INTS + 8);
            Vector3f normal = new Vector3f((byte) n, (byte) (n >> 8), (byte) (n >> 16));
            return pack(t.x, t.y, t.z, bi.dot(new Vector3f(t).cross(normal)) < 0 ? -1 : 1);
        }

        private static int pack(float x, float y, float z, float w) {
            return snorm(x) | snorm(y) << 8 | snorm(z) << 16 | snorm(w) << 24;
        }

        private static int snorm(float f) {
            return Math.round(Math.max(-1, Math.min(1, f)) * 127) & 255;
        }
    }
}
