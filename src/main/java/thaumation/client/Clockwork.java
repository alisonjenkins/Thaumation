package thaumation.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import thaumation.Thaumation;
import thaumation.golem.Pace;

/**
 * What moves under the glass of a Lunar Mind, in a golem's head and on a desk: two wheels, and the moon of this night on a
 * dial. It is measured in the pixels of the head, from the middle of the brass foot, and the dial looks towards -z.
 */
final class Clockwork {
    private static final RenderType METAL = EngineRenderer.SOLID;
    private static final RenderType MOON = RenderType.entityCutout(
            ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/lunar_dial.png"));
    private static final int TEETH = 9;
    private static final int SMALL_TEETH = 5;
    private static final float DIAL_HEIGHT = 2.6F;
    private static final float FACE = 0.95F;
    private static final float FACE_DEPTH = -1.36F;
    private static final int PACK_SHINE = 6;
    private static final int BRASS = 0xEBB04E;
    private static final int OLD_BRASS = 0xA97C43;
    private static final int STEEL = 0x8F9AA0;

    private static final EngineMesh STILL = metal(OLD_BRASS).box(2.3F, 2.3F, 0.4F, 0, DIAL_HEIGHT, -1.1F)
            .box(0.5F, 0.6F, 0.4F, 0, 1.2F, -1.1F).bar('z', 0.16F, 0.16F, -0.9F, 0.9F, -0.55F, 3.1F, 0, 6, true)
            .bar('z', 0.14F, 0.14F, -0.9F, 0.9F, 0.95F, 2, 0, 6, true).make();
    private static final EngineMesh BIG = metal(BRASS).gear(1.1F, 0.32F, TEETH, 4)
            .box(2.1F, 0.24F, 0.2F, 0, 0, 0).box(0.24F, 2.1F, 0.2F, 0, 0, 0).make();
    private static final EngineMesh SMALL = metal(STEEL).gear(0.5F, 0.28F, SMALL_TEETH, 4).box(0.9F, 0.2F, 0.2F, 0, 0, 0).make();
    private static final Map<Object, Turning> ALL = new WeakHashMap<>();

    private Clockwork() {
    }

    private static EngineMesh.Maker metal(int colour) {
        return new EngineMesh.Maker().tile(0, 0, 1).colour(colour);
    }

    /** How far the wheels of one Lunar Mind have turned. They take a moment to change their speed. */
    private static final class Turning {
        private float angle;
        private float speed;
        private long moved = -1;
    }

    /** The angle of the big wheel of the golem or block. */
    static float angle(Object whose, Pace pace) {
        Turning turning = ALL.computeIfAbsent(whose, w -> new Turning());
        if (turning.moved != Frames.number) {
            turning.moved = Frames.number;
            float goal = switch (pace) {
                case STILL -> 0;
                case SLOW -> 0.5F;
                case FAST -> 3;
            };
            turning.speed += (goal - turning.speed) * (1 - (float) Math.exp(-Frames.seconds * 3));
            turning.angle = (turning.angle + Frames.seconds * turning.speed) % (Mth.TWO_PI * SMALL_TEETH);
        }
        return turning.angle;
    }

    /** At the same pace for all that nobody knows more about, such as a golem on an item. */
    static float anyAngle() {
        return angle(Clockwork.class, Pace.SLOW);
    }

    static void forget() {
        ALL.clear();
    }

    static void draw(Matrix4f foot, MultiBufferSource buffers, float angle, int light) {
        VertexConsumer metal = buffers.getBuffer(METAL);
        STILL.draw(foot, metal, light);
        Matrix4f place = new Matrix4f(foot).translate(-0.55F, 3.1F, 0.1F).rotateZ(angle);
        BIG.draw(place, metal, light);
        place.set(foot).translate(0.95F, 2, 0.1F).rotateZ(-angle * TEETH / SMALL_TEETH);
        SMALL.draw(place, metal, light);
        moon(foot, buffers.getBuffer(MOON), shine(light));
    }

    /** The moon shines by itself, so that it can be read at night. Under Noble full light is a lamp, and the phase a blur. */
    private static int shine(int light) {
        return ShaderPack.inUse() ? LightTexture.pack(Math.max(LightTexture.block(light), PACK_SHINE), LightTexture.sky(light))
                : LightTexture.FULL_BRIGHT;
    }

    private static void moon(Matrix4f foot, VertexConsumer out, int light) {
        int phase = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getMoonPhase();
        float u = phase % 4 * 0.25F;
        float v = phase / 4 * 0.25F;
        corner(foot, out, FACE, DIAL_HEIGHT - FACE, u, v + 0.25F, light);
        corner(foot, out, -FACE, DIAL_HEIGHT - FACE, u + 0.25F, v + 0.25F, light);
        corner(foot, out, -FACE, DIAL_HEIGHT + FACE, u + 0.25F, v, light);
        corner(foot, out, FACE, DIAL_HEIGHT + FACE, u, v, light);
    }

    private static void corner(Matrix4f foot, VertexConsumer out, float x, float y, float u, float v, int light) {
        out.addVertex(foot, x, y, FACE_DEPTH).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(0, 1, 0);
    }
}
