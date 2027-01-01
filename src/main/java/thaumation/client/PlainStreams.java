package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import thaumation.block.EddyHeartBlockEntity;

/** Simpler streams, for where the graphics card cannot wind them: one soft band of light, and the things on it. */
final class PlainStreams {
    private static final int MOST = 60;

    private PlainStreams() {
    }

    static void draw(EddyHeartBlockEntity storm, float time, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        StreamShape streams = Storms.streams(storm);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atLowerCornerOf(storm.getBlockPos()));
        VertexConsumer out = buffers.getBuffer(Glow.layer(StreamView.TEXTURE));
        for (StreamShape.Line line : streams.lines()) {
            int around = LevelRenderer.getLightColor(storm.getLevel(), line.a);
            band(line, time, eye.toVector3f(), pose.last(), out, Glow.lit(Glow.day(storm.getLevel(), around, partialTick), around));
        }
        int drawn = 0;
        for (StreamShape.Item item : streams.items()) {
            if (drawn++ == MOST) {
                return;
            }
            pose.pushPose();
            pose.translate(item.at.x, item.at.y, item.at.z);
            pose.mulPose(Axis.YP.rotation(item.turn));
            pose.scale(item.size, item.size, item.size);
            Minecraft.getInstance().getItemRenderer().renderStatic(item.stack, ItemDisplayContext.GROUND, item.light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, storm.getLevel(), 0);
            pose.popPose();
        }
    }

    private static void band(StreamShape.Line line, float time, Vector3f eye, PoseStack.Pose at, VertexConsumer out, int light) {
        StreamCurve curve = line.curve;
        int colour = FastColor.ARGB32.colorFromFloat((line.open ? 1 : 0.35F) * (0.5F + 0.5F * line.busy), line.red, line.green, line.blue);
        Vector3f[] sides = new Vector3f[curve.at.length];
        for (int i = 0; i < sides.length; i++) {
            float wave = 1 + 0.16F * Mth.sin(curve.far[i] * 3 - time * 5);
            sides[i] = new Vector3f(curve.at[i]).sub(eye).cross(curve.along[i]).normalize((0.1F + 0.2F * line.busy) * wave);
        }
        for (int i = 0; i < sides.length - 1; i++) {
            corner(curve, sides, i, -1, time, at, out, colour, light);
            corner(curve, sides, i, 1, time, at, out, colour, light);
            corner(curve, sides, i + 1, 1, time, at, out, colour, light);
            corner(curve, sides, i + 1, -1, time, at, out, colour, light);
        }
    }

    private static void corner(StreamCurve curve, Vector3f[] sides, int i, int side, float time, PoseStack.Pose at, VertexConsumer out, int colour,
            int light) {
        Vector3f p = new Vector3f(curve.at[i]).fma(side, sides[i]);
        out.addVertex(at, p.x, p.y, p.z).setColor(colour).setUv(curve.far[i] * 0.22F - time * 0.25F % 1, 0.25F + side * 0.24F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }
}
