package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import thaumation.block.EddyHeartBlockEntity;

/** A smaller storm drawn item by item, as the game draws dropped ones, for where the graphics card cannot draw it. */
final class PlainStorm {
    /** Each item costs the processor time in every frame; this many stay well under a millisecond. */
    private static final int MOST = 120;
    private static final double HEIGHT = 6.5;

    private PlainStorm() {
    }

    static void draw(EddyHeartBlockEntity storm, Mood mood, PoseStack pose, MultiBufferSource buffers) {
        Minecraft game = Minecraft.getInstance();
        int light = LevelRenderer.getLightColor(storm.getLevel(), storm.getBlockPos().above());
        double time = mood.turned();
        int drawn = 0;
        for (Map.Entry<Integer, ItemStack> kind : storm.shown().entrySet()) {
            if (drawn++ == MOST) {
                return;
            }
            RandomSource random = RandomSource.create(kind.getKey() * 7919L);
            double h = .5 - .5 * Math.cos(Math.TAU * (random.nextDouble() + time * (.022 + .02 * random.nextDouble())));
            double angle = Math.TAU * random.nextDouble() - time * .42 + h * (4.4 + 2.2 * mood.deep());
            double radius = (.8 + (.35 * h + h * h) * (1.5 + random.nextDouble())) * (1 - mood.deep() * .3 * (1 - h * h));
            pose.pushPose();
            pose.translate(.5 + Math.cos(angle) * radius, 1.1 + h * HEIGHT, .5 + Math.sin(angle) * radius);
            pose.mulPose(Axis.YP.rotation((float) ((time * (.5 + random.nextDouble()) + kind.getKey()) % Math.TAU)));
            game.getItemRenderer().renderStatic(kind.getValue(), ItemDisplayContext.GROUND, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, storm.getLevel(), 0);
            pose.popPose();
        }
    }
}
