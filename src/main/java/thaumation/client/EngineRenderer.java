package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import thaumation.Thaumation;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;

/** Draws what moves on an Engine. What stands still is in its block model. */
final class EngineRenderer implements BlockEntityRenderer<EssentiaEngineBlockEntity> {
    private static final int VIEW_DISTANCE = 96;
    private static final double ITEMS_FROM = 40;
    private static final float ITEM_SIZE = 0.9F;
    /** The share of the time after the work in which its result is seen. */
    private static final float SHOWN = 0.6F;
    private static final float ARM_RADIUS = 0.4F;
    private static final float ARM_HEIGHT = 0.95F;
    private static final float CORNER = 0.8125F;
    private static final float JAR_BOTTOM = 0.3125F;
    private static final float JAR_HEIGHT = 0.4375F;
    private static final int ORB_ROWS = 7;
    private static final int ORB_COLUMNS = 10;
    static final RenderType SOLID = RenderType.entityCutout(texture("essentia_engine"));
    /** It does not write depth, so that what is behind the glass still shows. */
    private static final RenderType GLASS = RenderType.entityTranslucentEmissive(texture("essentia_engine"));
    private static final RenderType GLOW = RenderType.eyes(texture("engine_glow"));

    private final Matrix4f place = new Matrix4f();
    private final Matrix4f part = new Matrix4f();
    private final Matrix4f[] plates = new Matrix4f[EngineMotion.ARMS * 2];
    private final float[] orb = new float[(2 * ORB_ROWS + 1) * (2 * ORB_COLUMNS + 1) * 3];
    private int orbRows = ORB_ROWS;
    private int orbColumns = ORB_COLUMNS;

    EngineRenderer() {
        for (int i = 0; i < plates.length; i++) {
            plates[i] = new Matrix4f();
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/" + name + ".png");
    }

    @Override
    public void render(EssentiaEngineBlockEntity engine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        EngineMotion motion = EngineMotion.of(engine);
        BlockPos pos = engine.getBlockPos();
        int above = engine.getLevel() == null ? light : LevelRenderer.getLightColor(engine.getLevel(), pos.above(2));
        double distance = Math.sqrt(pos.getCenter().add(0.5, 1, 0.5).distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()));
        EngineParts parts = EngineParts.at(distance);
        pose.pushPose();
        pose.translate(1, 0, 1);
        Matrix4f base = pose.last().pose();
        solid(motion, parts, base, buffers.getBuffer(SOLID), above);
        jars(engine, motion, parts, base, buffers.getBuffer(SOLID));
        if (distance < ITEMS_FROM && engine.engineWork().single()) {
            oneItem(engine, motion, pose, buffers, above);
        } else if (distance < ITEMS_FROM && !engine.result().isEmpty() && EngineShape.of(engine.aspect()) == EngineShape.FABRICO) {
            items(engine, motion, pose, buffers, above);
        }
        glass(motion, parts, base, buffers.getBuffer(GLASS), above);
        // Packs make their own glow, and some draw this one as a dark square.
        if (!ShaderPack.inUse()) {
            glow(motion, pose, buffers.getBuffer(GLOW));
        }
        pose.popPose();
    }

    private void solid(EngineMotion motion, EngineParts parts, Matrix4f base, VertexConsumer out, int light) {
        for (int i = 0; i < EngineMotion.ARMS; i++) {
            arm(motion, parts, base, i, out, light);
        }
        place.set(base).translate(0, 0.9F, 0).rotateY(motion.table).rotateX(Mth.HALF_PI);
        parts.table.draw(place, out, light);
        for (int i = 0; i < EngineMotion.HOOPS; i++) {
            float[] hoop = motion.hoops[i];
            place.set(base).translate(0, hoop[1], 0).rotateX(hoop[2] * Mth.DEG_TO_RAD).rotateZ(hoop[3] * Mth.DEG_TO_RAD)
                    .rotateX(hoop[5]).rotateZ(hoop[4]).scale(hoop[0], hoop[0], Math.min(0.5F, hoop[0]));
            parts.hoops[i].draw(place, out, light);
        }
        float lively = Math.min(1, motion.speed);
        orb(motion, parts.close() ? 2 : 1, base, out);
        place.set(base).rotateY(-motion.runes * Mth.TWO_PI);
        parts.runes.draw(place, out, colour(motion, motion.holds ? 0.5F + 0.5F * lively : 0.3F, 255), LightTexture.FULL_BRIGHT);
        if (parts.plain()) {
            return;
        }
        for (int side = 0; side < 2; side++) {
            place.set(base).rotateY(side * Mth.PI).translate(-0.1F, 0.52F, 0.75F).rotateZ(motion.wheels);
            parts.bigWheel.draw(place, out, light);
            place.set(base).rotateY(side * Mth.PI).translate(0.135F, 0.47F, 0.75F).rotateZ(-motion.wheels * 9 / 7);
            parts.smallWheel.draw(place, out, light);
            float rise = motion.holds ? Math.min(1.25F, 0.25F + motion.speed * 0.55F) : 0.15F;
            place.set(base).translate(CORNER, 0.93F, CORNER).rotateY(motion.governor + side * Mth.PI).rotateZ(rise * 0.85F);
            parts.ball.draw(place, out, light);
        }
    }

    /** The store keeps the essentia's own colour, as in any other jar. */
    private void jars(EssentiaEngineBlockEntity engine, EngineMotion motion, EngineParts parts, Matrix4f base, VertexConsumer out) {
        if (motion.jars < 0.02F || engine.aspect() == null) {
            return;
        }
        int colour = 0xFF000000 | engine.aspect().value().color();
        for (int side = -1; side <= 1; side += 2) {
            place.set(base).translate(-CORNER, JAR_BOTTOM + 0.01F, side * CORNER).rotateY(motion.time * 0.4F)
                    .scale(1, JAR_HEIGHT * 0.94F * motion.jars, 1);
            parts.essence.draw(place, out, colour, LightTexture.FULL_BRIGHT);
        }
    }

    private void arm(EngineMotion motion, EngineParts parts, Matrix4f base, int arm, VertexConsumer out, int light) {
        float[] angles = motion.arms[arm];
        place.set(base).rotateY(motion.table + arm * Mth.TWO_PI / EngineMotion.ARMS).translate(ARM_RADIUS, ARM_HEIGHT, 0)
                .rotateZ(-angles[0] * Mth.DEG_TO_RAD);
        parts.limb.draw(place, out, light);
        for (int i = 0; i < 3; i++) {
            place.translate(0, EngineParts.LENGTHS[i], 0).rotateZ((angles[i] - angles[i + 1]) * Mth.DEG_TO_RAD);
            if (!parts.plain()) {
                parts.joint.draw(place, out, light);
            }
            part.set(place).rotateY(angles[4] * Mth.DEG_TO_RAD * (i == 0 ? 0.5F : 1));
            parts.plates[i].draw(part, out, light);
            if (i < 2) {
                plates[arm * 2 + i].set(part);
            }
        }
    }

    private void glass(EngineMotion motion, EngineParts parts, Matrix4f base, VertexConsumer out, int light) {
        float lively = Math.min(1, motion.speed);
        // Without essentia to light it, glass is as dark as its surroundings.
        float day = Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F;
        int colour = colour(motion, motion.holds ? 0.75F + 0.25F * lively : 0.25F + 0.5F * day, 255);
        for (int i = 0; i < plates.length; i++) {
            parts.glass[i % 2].draw(plates[i], out, colour, LightTexture.FULL_BRIGHT);
        }
        for (int side = -1; side <= 1; side += 2) {
            place.set(base).translate(-CORNER, JAR_BOTTOM, side * CORNER).scale(1, JAR_HEIGHT, 1);
            int grey = (int) (70 + 150 * day);
            parts.jar.draw(place, out, 110 << 24 | grey << 16 | grey << 8 | grey, LightTexture.FULL_BRIGHT);
        }
    }

    /** The essentia itself. Spikes and ripples move over it, so its points are worked out each time. */
    private void orb(EngineMotion motion, int detail, Matrix4f base, VertexConsumer out) {
        orbRows = ORB_ROWS * detail;
        orbColumns = ORB_COLUMNS * detail;
        float t = motion.time * (0.4F + motion.speed * 0.8F);
        int at = 0;
        for (int row = 0; row <= orbRows; row++) {
            float up = Mth.PI * row / orbRows;
            for (int column = 0; column <= orbColumns; column++) {
                float a = Mth.TWO_PI * (column % orbColumns) / orbColumns;
                float x = Mth.sin(up) * Mth.cos(a);
                float y = Mth.cos(up);
                float z = Mth.sin(up) * Mth.sin(a);
                float r = 1;
                if (motion.spikes > 0.01F) {
                    float s = 0.5F + 0.5F * Mth.sin(x * 5.1F + t * 1.3F) * Mth.sin(y * 4.7F - t) * Mth.sin(z * 5.3F + t * 0.8F);
                    r += motion.spikes * ((float) Math.pow(s, 2.5) * 1.5F - 0.25F);
                }
                r += motion.ripples * 0.09F * (Mth.sin(y * 9 - t * 4) + Mth.sin(x * 7 + t * 3));
                orb[at++] = x * r;
                orb[at++] = y * r;
                orb[at++] = z * r;
            }
        }
        orbPlace(motion, place.set(base));
        int colour = colour(motion, motion.holds ? 0.85F + 0.15F * Math.min(1, motion.speed) : 0.45F, 255);
        for (int row = 0; row < orbRows; row++) {
            for (int column = 0; column < orbColumns; column++) {
                orbCorner(row, column, colour, out);
                orbCorner(row, column + 1, colour, out);
                orbCorner(row + 1, column + 1, colour, out);
                orbCorner(row + 1, column, colour, out);
            }
        }
    }

    private static Matrix4f orbPlace(EngineMotion motion, Matrix4f m) {
        float size = motion.orbSize * (1 + 0.03F * Mth.sin(motion.work * 2));
        return m.translate(0, motion.orbHeight + Mth.sin(motion.time * 1.5F) * 0.02F, 0).rotateY(motion.orbTurn).scale(size);
    }

    private void orbCorner(int row, int column, int colour, VertexConsumer out) {
        int i = (row * (orbColumns + 1) + column) * 3;
        float x = orb[i];
        float y = orb[i + 1];
        float z = orb[i + 2];
        out.addVertex(place.m00() * x + place.m10() * y + place.m20() * z + place.m30(),
                place.m01() * x + place.m11() * y + place.m21() * z + place.m31(),
                place.m02() * x + place.m12() * y + place.m22() * z + place.m32(), colour,
                0.5F + 0.25F * column / orbColumns, 0.25F * row / orbRows, OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0, 1, 0);
    }

    /** A soft light around the essentia, always turned to the eye. */
    private void glow(EngineMotion motion, PoseStack pose, VertexConsumer out) {
        pose.pushPose();
        pose.translate(0, motion.orbHeight, 0);
        Quaternionf eye = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        pose.mulPose(eye);
        float size = motion.orbSize * 3.5F;
        int colour = colour(motion, (motion.holds ? 0.34F : 0.14F) * Math.min(1.3F, 0.4F + motion.speed * 0.6F) + motion.made * 0.15F, 255);
        PoseStack.Pose at = pose.last();
        for (int i = 0; i < 4; i++) {
            float x = i == 0 || i == 3 ? -1 : 1;
            float y = i < 2 ? -1 : 1;
            out.addVertex(at, x * size, y * size, 0).setColor(colour).setUv((x + 1) / 2, (1 - y) / 2).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        }
        pose.popPose();
    }

    private static void items(EssentiaEngineBlockEntity engine, EngineMotion motion, PoseStack pose, MultiBufferSource buffers, int light) {
        item(engine, engine.result(), ItemDisplayContext.GROUND, 0, motion.itemHeight - 0.12F, motion.time * 0.8F, 0.75F + 0.35F * motion.made, pose, buffers, light);
        if (engine.state() != EngineState.WORKING) {
            return;
        }
        List<ItemStack> parts = engine.shownItems().stream().filter(stack -> !stack.isEmpty()).toList();
        for (int i = 0; i < parts.size(); i++) {
            float angle = motion.time * 0.7F + Mth.TWO_PI * i / parts.size();
            // They draw in as the work begins anew.
            float radius = 0.44F - 0.3F * motion.made;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(angle));
            item(engine, parts.get(i), ItemDisplayContext.GROUND, radius, motion.itemHeight - 0.08F + 0.04F * Mth.sin(motion.time * 2 + i), motion.time, 0.38F, pose, buffers, light);
            pose.popPose();
        }
    }

    /** What was made shows for a moment, and then the next thing sinks into its place. */
    private static void oneItem(EssentiaEngineBlockEntity engine, EngineMotion motion, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = 1 - motion.made;
        if (age < SHOWN && !motion.out.isEmpty()) {
            float size = workSize(motion.out) * Math.min(1, Math.min(age, SHOWN - age) * 7);
            item(engine, motion.out, ItemDisplayContext.FIXED, 0, motion.itemHeight, motion.time * 0.8F, size, pose, buffers, light);
        } else if (!engine.input().isEmpty()) {
            float in = motion.out.isEmpty() ? 1 : (age - SHOWN) / (1 - SHOWN);
            item(engine, engine.input(), ItemDisplayContext.FIXED, 0, motion.itemHeight + 0.4F * (1 - in) * (1 - in), motion.time * 0.8F, workSize(engine.input()) * in, pose, buffers, light);
        }
    }

    /** A piece being worked on shows around the orb, not inside it. */
    private static float workSize(ItemStack stack) {
        return Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0).isGui3d() ? 1.15F : 0.65F;
    }

    private static void item(EssentiaEngineBlockEntity engine, ItemStack stack, ItemDisplayContext as, float x, float y, float turn, float size, PoseStack pose,
            MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.YP.rotation(turn));
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, as, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                engine.getLevel(), 0);
        pose.popPose();
    }

    private static int colour(EngineMotion motion, float k, int alpha) {
        float[] c = motion.orbColour;
        return alpha << 24 | part(c[0] * k) << 16 | part(c[1] * k) << 8 | part(c[2] * k);
    }

    private static int part(float value) {
        return Mth.clamp((int) (value * 255), 0, 255);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(EssentiaEngineBlockEntity engine) {
        Vec3 foot = Vec3.atLowerCornerOf(engine.getBlockPos()).add(1, 0, 1);
        return new AABB(foot.add(-1.3, 0, -1.3), foot.add(1.3, 3.2, 1.3));
    }
}
