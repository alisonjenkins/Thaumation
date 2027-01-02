package thaumation.client;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import thaumation.ClientConfig;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.calling.CallingEventPayload;
import thaumation.calling.CallingPayload;
import thaumation.calling.CallingPayload.Pull;
import thaumation.calling.CallingSight;
import thaumation.calling.Want;
import thaumation.storage.StormState;

/** What a player sees in a storm besides its items: the void in a Gyre, and the Calling. Places are in blocks from the Heart's corner. */
final class CallingView {
    private static final ResourceLocation RUNE_RING = texture("rune_ring");
    private static final ResourceLocation RUNES = texture("runes");
    private static final ResourceLocation VOID = texture("void");
    private static final ResourceLocation RING = texture("closing_ring");

    /** Where the seed is in a Gyre. The motion of its items leaves the same place empty. */
    private static final Vector3f MIDDLE = new Vector3f(0.5F, 2.6F, 0.5F);
    private static final float VOID_HALF = 0.75F;

    private static final int LETTERS = 8;
    private static final int STEPS = 24;
    /** Where the ribbon and the speck are in the texture of streams. */
    private static final float RIBBON = 0.617F;
    private static final float RIBBON_HALF = 0.1F;
    private static final float SPECK = 0.25F;

    private static final float SYMBOL = 0.42F;
    private static final float SYMBOL_HEIGHT = 1.75F;
    private static final float CLOSED = 0.5F;
    private static final float OPEN = 1.25F;
    /** Seconds. */
    private static final float DRINK = 1.6F;
    private static final float SLIP = 1.2F;
    private static final float FALL = 1.5F;
    private static final int PALE = 0xC9BFE8;
    private static final int SPENT = 0x6B5F7A;

    private static final Map<EddyHeartBlockEntity, CallingView> VIEWS = new WeakHashMap<>();

    private record Past(CallingEventPayload what, double since) {
    }

    private final CallingSounds sounds;
    private final List<Past> past = new ArrayList<>();
    private Set<BlockPos> pulled = Set.of();
    private float progress;
    private float strength;
    private double lastDrawn;

    private CallingView(EddyHeartBlockEntity storm) {
        sounds = new CallingSounds(storm);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/" + name + ".png");
    }

    /** Ordo and Motus have nearly the same colour, so here they lie further apart. */
    static int colour(Want want) {
        return switch (want) {
            case ORDO -> 0xFFF6DC;
            case VACUOS -> 0xA07BE0;
            case MOTUS -> 0x86B8FF;
        };
    }

    static void tick() {
        Set<EddyHeartBlockEntity> heard = CallingSight.heard();
        heard.removeIf(storm -> storm.isRemoved() || storm.getLevel() != Minecraft.getInstance().level);
        VIEWS.keySet().retainAll(heard);
        if (!Minecraft.getInstance().isPaused()) {
            heard.forEach(storm -> VIEWS.computeIfAbsent(storm, CallingView::new).tick(storm));
        }
    }

    private void tick(EddyHeartBlockEntity storm) {
        for (CallingEventPayload event = storm.sight().next(); event != null; event = storm.sight().next()) {
            past.add(new Past(event, Storms.clock()));
            sounds.hear(event);
        }
        past.removeIf(p -> Storms.clock() - p.since > Math.max(DRINK, Math.max(SLIP, FALL)));
        CallingPayload now = storm.sight().now();
        Set<BlockPos> before = pulled;
        pulled = new HashSet<>(storm.sight().pulled());
        if (now != null) {
            now.pulls().stream().filter(pull -> !before.contains(pull.mooring())).forEach(sounds::pulls);
        }
        sounds.tick(now == null ? -1 : now.progress());
    }

    /** What the box must hold so that nothing of this is left out. */
    static AABB around(EddyHeartBlockEntity storm, AABB box) {
        CallingView view = VIEWS.get(storm);
        if (view == null) {
            return box;
        }
        AABB all = box.minmax(new AABB(storm.getBlockPos()).inflate(7, 7, 7));
        for (BlockPos pos : storm.sight().pulled()) {
            all = all.minmax(new AABB(pos).inflate(2, 3, 2));
        }
        for (Past p : view.past) {
            all = all.minmax(new AABB(p.what.at()).inflate(2, 3, 2)).minmax(new AABB(p.what.from()).inflate(2, 3, 2));
        }
        return all;
    }

    static void draw(EddyHeartBlockEntity storm, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        float deep = Mood.of(storm).deep();
        if (deep > 0.01F) {
            new Brush(storm, partialTick, pose, buffers).facing(VOID, MIDDLE, VOID_HALF * deep, 0, 0, 1, 1, 0xFFFFFF, 1);
        }
        CallingView view = VIEWS.get(storm);
        if (view != null) {
            view.paint(new Brush(storm, partialTick, pose, buffers), partialTick);
        }
    }

    private void paint(Brush brush, float partialTick) {
        double clock = Storms.clock();
        float passed = (float) Math.clamp(clock - lastDrawn, 0, 0.1);
        lastDrawn = clock;
        CallingPayload now = brush.storm.sight().now();
        progress += ((now == null ? progress : now.progress()) - progress) * (1 - (float) Math.exp(-passed * 1.5));
        // A storm that answers falls quiet at once; one that is lost lets go more slowly.
        float fading = past.stream().anyMatch(p -> p.what.kind() == CallingEventPayload.Kind.WON) ? 6 : 1.2F;
        strength = Mth.clamp(strength + passed * (now == null ? -fading : 0.5F), 0, 1);
        if (now == null && strength == 0) {
            progress = 0;
        }
        boolean calm = ClientConfig.REDUCED_EFFECTS.get();
        float time = (float) (clock % 4096);
        if (strength > 0) {
            letters(brush, time, calm);
            if (!calm) {
                wind(brush, time);
            }
        }
        if (now != null) {
            double ticks = brush.storm.getLevel().getGameTime() + partialTick;
            for (Pull pull : now.pulls()) {
                pull(brush, pull, brush.storm.sight().left(pull, ticks), time, calm);
            }
        }
        for (Past p : past) {
            float age = (float) (clock - p.since);
            switch (p.what.kind()) {
                case ANSWERED -> drink(brush, p.what, age / DRINK);
                case SLIPPED -> slip(brush, p.what, age / SLIP);
                default -> {
                }
            }
        }
        if (now == null && brush.storm.state().phase() == StormState.Phase.WAITING) {
            float breath = calm ? 0.55F : 0.5F + 0.15F * Mth.sin(time * 1.1F);
            brush.flat(RUNE_RING, new Vector3f(0.5F, 0.06F, 0.5F), 1.7F, calm ? 0 : time * 0.08F, PALE, breath * (1 - strength));
        }
    }

    private static void pull(Brush brush, Pull pull, float left, float time, boolean calm) {
        int colour = colour(pull.want());
        float fresh = Math.min(1, (1 - left) * 8);
        Vector3f top = brush.place(pull.mooring(), 0.95F);
        Vector3f sign = brush.place(pull.mooring(), SYMBOL_HEIGHT);
        ribbon(brush, top, colour, fresh, time, calm);
        brush.flat(RUNE_RING, brush.place(pull.mooring(), 0.06F), 0.95F, calm ? 0 : time * 0.5F, colour, 0.85F * fresh);
        brush.facing(StreamView.TEXTURE, sign, 1.0F, 0, 0.75F, SPECK, 1, colour, 0.35F * fresh);
        Holder<IAspect> aspect = pull.want().aspect(brush.storm.getLevel());
        if (aspect != null) {
            brush.facing(aspect.value().texture(), sign, SYMBOL * (0.6F + 0.4F * fresh), 0, 0, 1, 1, colour, fresh);
        }
        brush.facing(RING, sign, CLOSED + (OPEN - CLOSED) * left, 0, 0, 1, 1, colour, 0.95F * fresh);
    }

    /** Light that the storm draws out of a Mooring. */
    private static void ribbon(Brush brush, Vector3f from, int colour, float alpha, float time, boolean calm) {
        Vector3f to = MIDDLE;
        for (int strand = 0; strand < (calm ? 1 : 2); strand++) {
            Vector3f[] line = new Vector3f[STEPS + 1];
            float[] light = new float[line.length];
            Vector3f side = new Vector3f(to).sub(from).cross(0, 1, 0);
            side.normalize(side.lengthSquared() < 1e-4F ? 0 : 1);
            for (int i = 0; i < line.length; i++) {
                float q = (float) i / STEPS;
                float turn = q * 7 - (calm ? 0 : time * 2.4F) + strand * Mth.PI;
                float wide = 0.32F * Mth.sin(Mth.PI * q);
                line[i] = new Vector3f(from).lerp(to, q).add(0, 0.5F * Mth.sin(Mth.PI * q) + wide * Mth.sin(turn), 0)
                        .fma(wide * Mth.cos(turn), side);
                light[i] = alpha * 0.8F * Math.min(1, 5 * (1 - q));
            }
            brush.band(line, light, 0.11F, RIBBON, RIBBON_HALF, -time * 0.9F, colour);
        }
    }

    /** Essentia that goes from the jar to the Mooring and on into the storm. */
    private static void drink(Brush brush, CallingEventPayload what, float q) {
        Vector3f jar = brush.place(what.from(), 0.9F);
        Vector3f mooring = brush.place(what.at(), 0.95F);
        Vector3f heart = MIDDLE;
        int colour = colour(what.want());
        for (int i = 0; i < 18; i++) {
            float at = q * 1.6F - i * 0.033F;
            if (at <= 0 || at >= 1) {
                continue;
            }
            float half = at * 2 % 1;
            Vector3f p = new Vector3f(at < 0.5F ? jar : mooring).lerp(at < 0.5F ? mooring : heart, half)
                    .add(0, 0.9F * Mth.sin(Mth.PI * half), 0)
                    .add(0.12F * Mth.sin(i * 2.4F), 0.12F * Mth.sin(i * 1.7F), 0.12F * Mth.cos(i * 2.4F));
            brush.facing(StreamView.TEXTURE, p, 0.3F - 0.008F * i, 0, 0.75F, SPECK, 1, colour, 1);
        }
        if (q < 1) {
            brush.facing(RING, brush.place(what.at(), SYMBOL_HEIGHT), CLOSED + 0.5F * q, 0, 0, 1, 1, colour, (1 - q) * (1 - q));
        }
    }

    private static void slip(Brush brush, CallingEventPayload what, float q) {
        if (q >= 1) {
            return;
        }
        Vector3f at = brush.place(what.at(), SYMBOL_HEIGHT - 1.2F * q * q);
        Holder<IAspect> aspect = what.want().aspect(brush.storm.getLevel());
        if (aspect != null) {
            brush.facing(aspect.value().texture(), at, SYMBOL * (1 - 0.4F * q), 0, 0, 1, 1, SPENT, 1 - q);
        }
        brush.flat(RUNE_RING, brush.place(what.at(), 0.06F), 0.95F + 0.5F * q, 0, SPENT, 0.8F * (1 - q));
    }

    private void letters(Brush brush, float time, boolean calm) {
        int most = calm ? 8 : 40;
        float shown = most * (0.3F + 0.7F * progress);
        for (int i = 0; i < most && i < shown; i++) {
            float high = (1.2F + 2.5F * part(i, 5)) * (1 + (calm ? 0 : progress));
            float life = time * 0.2F + part(i, 2);
            float q = life % 1;
            int round = (int) life;
            float angle = Mth.TWO_PI * part(i + 61 * round, 3) + (calm ? 0 : q * 0.9F);
            float far = 1.4F + 4.2F * part(i + 61 * round, 4);
            Vector3f at = new Vector3f(0.5F + far * Mth.cos(angle), 0.3F + q * high, 0.5F + far * Mth.sin(angle));
            float light = strength * Math.min(1, 6 * q) * Math.min(1, 2.5F * (1 - q)) * 0.9F;
            int letter = (int) (part(i + 61 * round, 6) * LETTERS);
            brush.standing(RUNES, at, 0.24F, 0.48F, (float) letter / LETTERS, 0, (letter + 1F) / LETTERS, 0.25F, PALE, light);
        }
    }

    private void wind(Brush brush, float time) {
        for (int i = 0; i < 7; i++) {
            float far = 2.6F + 3.4F * part(i, 7);
            float high = 0.4F + 5 * part(i, 8);
            float start = Mth.TWO_PI * part(i, 9) - time * (1.1F + 0.7F * part(i, 10));
            Vector3f[] line = new Vector3f[STEPS + 1];
            float[] light = new float[line.length];
            for (int j = 0; j < line.length; j++) {
                float q = (float) j / STEPS;
                float angle = start + q * 1.9F;
                line[j] = new Vector3f(0.5F + far * Mth.cos(angle), high + 0.25F * Mth.sin(angle * 2 + i), 0.5F + far * Mth.sin(angle));
                light[j] = strength * (0.1F + 0.3F * progress) * Mth.sin(Mth.PI * q);
            }
            brush.band(line, light, 0.14F + 0.12F * progress, RIBBON, RIBBON_HALF, 0, 0xE4E6F4);
        }
    }

    /** From 0 to 1: always the same for the same numbers. */
    private static float part(int i, int salt) {
        int h = i * 0x9E3779B1 + salt * 0x85EBCA77;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) & 0xFFFF) / 65536F;
    }

    /** Draws light in the air around one storm. */
    private static final class Brush {
        final EddyHeartBlockEntity storm;
        private final MultiBufferSource buffers;
        private final PoseStack.Pose at;
        private final Vector3f left;
        private final Vector3f up;
        private final Vector3f eye;
        private final int light;

        Brush(EddyHeartBlockEntity storm, float partialTick, PoseStack pose, MultiBufferSource buffers) {
            this.storm = storm;
            this.buffers = buffers;
            at = pose.last();
            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            left = camera.getLeftVector();
            up = camera.getUpVector();
            eye = camera.getPosition().subtract(storm.getBlockPos().getX(), storm.getBlockPos().getY(), storm.getBlockPos().getZ()).toVector3f();
            int around = LevelRenderer.getLightColor(storm.getLevel(), storm.getBlockPos().above());
            light = Glow.lit(Glow.day(storm.getLevel(), around, partialTick), around);
        }

        Vector3f place(BlockPos pos, float height) {
            BlockPos from = pos.subtract(storm.getBlockPos());
            return new Vector3f(from.getX() + 0.5F, from.getY() + height, from.getZ() + 0.5F);
        }

        void facing(ResourceLocation texture, Vector3f p, float half, float u0, float v0, float u1, float v1, int colour, float alpha) {
            quad(texture, p, new Vector3f(left).mul(-half), new Vector3f(up).mul(half), u0, v0, u1, v1, colour, alpha);
        }

        /** Upright, turned towards the eye. */
        void standing(ResourceLocation texture, Vector3f p, float halfWide, float halfHigh, float u0, float v0, float u1, float v1, int colour,
                float alpha) {
            Vector3f right = new Vector3f(p.z - eye.z, 0, eye.x - p.x).mul(-1);
            quad(texture, p, right.lengthSquared() < 1e-4F ? right : right.normalize(halfWide), new Vector3f(0, halfHigh, 0), u0, v0, u1, v1, colour, alpha);
        }

        void flat(ResourceLocation texture, Vector3f p, float half, float turn, int colour, float alpha) {
            float x = Mth.cos(turn) * half;
            float z = Mth.sin(turn) * half;
            quad(texture, p, new Vector3f(x, 0, z), new Vector3f(z, 0, -x), 0, 0, 1, 1, colour, alpha);
        }

        private void quad(ResourceLocation texture, Vector3f p, Vector3f right, Vector3f high, float u0, float v0, float u1, float v1, int colour,
                float alpha) {
            int c = shade(colour, alpha);
            if (c >>> 24 == 0) {
                return;
            }
            VertexConsumer out = buffers.getBuffer(Glow.layer(texture));
            vertex(out, new Vector3f(p).sub(right).sub(high), u0, v1, c);
            vertex(out, new Vector3f(p).add(right).sub(high), u1, v1, c);
            vertex(out, new Vector3f(p).add(right).add(high), u1, v0, c);
            vertex(out, new Vector3f(p).sub(right).add(high), u0, v0, c);
        }

        /** A band along a line, always turned towards the eye, out of the texture of streams. */
        void band(Vector3f[] line, float[] alpha, float half, float v, float halfV, float shift, int colour) {
            VertexConsumer out = buffers.getBuffer(Glow.layer(StreamView.TEXTURE));
            Vector3f[] sides = new Vector3f[line.length];
            float[] seen = new float[line.length];
            for (int i = 0; i < line.length; i++) {
                Vector3f along = new Vector3f(line[Math.min(i + 1, line.length - 1)]).sub(line[Math.max(i - 1, 0)]);
                Vector3f sight = new Vector3f(line[i]).sub(eye);
                float most = sight.length() * along.length();
                Vector3f side = sight.cross(along);
                // Where the line runs at the eye, its bands lie on each other and would shine as a star.
                seen[i] = most == 0 ? 0 : Math.min(1, 2.5F * side.length() / most);
                sides[i] = side.lengthSquared() < 1e-6F ? side.zero() : side.normalize(half);
            }
            float from = shift - Mth.floor(shift);
            for (int i = 0; i < line.length - 1; i++) {
                for (int k = 0; k < 4; k++) {
                    int j = k < 2 ? i : i + 1;
                    int s = k == 0 || k == 3 ? -1 : 1;
                    vertex(out, new Vector3f(line[j]).fma(s, sides[j]), from + 2F * j / line.length, v + s * halfV, shade(colour, alpha[j] * seen[j]));
                }
            }
        }

        private static int shade(int colour, float alpha) {
            return Mth.clamp(Math.round(alpha * 255), 0, 255) << 24 | colour;
        }

        private void vertex(VertexConsumer out, Vector3f p, float u, float v, int colour) {
            out.addVertex(at, p.x, p.y, p.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        }
    }
}
