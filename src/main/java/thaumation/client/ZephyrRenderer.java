package thaumation.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import thaumation.Thaumation;
import thaumation.zephyr.ZephyrBlockEntity;

/** Draws the breath of air above its dish, the motes in it, and what it carries. */
final class ZephyrRenderer implements BlockEntityRenderer<ZephyrBlockEntity> {
    private static final int VIEW_DISTANCE = 48;
    private static final double MOTES_FROM = 20;
    private static final int RIBBONS = 3;
    private static final int SEGMENTS = 12;
    private static final int MOTES = 7;
    private static final float FOOT = 0.34F;
    private static final float HEIGHT = 0.62F;
    private static final Vec3 HEART = new Vec3(0.5, 0.6, 0.5);
    private static final int AIR = 0xCEECE8;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/zephyr.png");
    private static final RenderType BREATH = RenderType.entityTranslucentEmissive(TEXTURE);
    /** The same, but it leaves depth: Noble paints its sky over whatever does not. */
    private static final RenderType PACK_BREATH = RenderType.create("thaumation_zephyr", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
            1536, true, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(TEXTURE, false, false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setOverlayState(RenderStateShard.OVERLAY)
                    .createCompositeState(false));
    private static final Map<ZephyrBlockEntity, Motion> ALL = new WeakHashMap<>();

    private final Quaternionf eye = new Quaternionf();
    private final Vector3f corner = new Vector3f();

    /** How far the air has turned, and how lively it is: 0 at rest and 1 when stirred. */
    private static final class Motion {
        private float turn;
        private float lively;
        private long moved = -1;

        private static Motion of(ZephyrBlockEntity zephyr) {
            Motion motion = ALL.computeIfAbsent(zephyr, z -> new Motion());
            if (motion.moved != Frames.number) {
                motion.moved = Frames.number;
                float goal = zephyr.stirred() ? 1 : 0;
                motion.lively += (goal - motion.lively) * (1 - (float) Math.exp(-Frames.seconds * (goal > motion.lively ? 7 : 1.8F)));
                motion.turn += Frames.seconds * (0.9F + 5 * motion.lively);
            }
            return motion;
        }
    }

    static void forget() {
        ALL.clear();
    }

    @Override
    public void render(ZephyrBlockEntity zephyr, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (zephyr.getLevel() == null) {
            return;
        }
        Motion motion = Motion.of(zephyr);
        int above = LevelRenderer.getLightColor(zephyr.getLevel(), zephyr.getBlockPos().above());
        for (ZephyrBlockEntity.Seen seen : zephyr.seen()) {
            drift(zephyr, seen, partialTick, pose, buffers, above);
        }
        if (ShaderPack.shadowPass()) {
            return;
        }
        // Air has no light of its own, so it is as dark as its surroundings.
        float day = Math.max(LightTexture.block(above), LightTexture.sky(above) * ((ClientLevel) zephyr.getLevel()).getSkyDarken(partialTick)) / 15F;
        boolean pack = ShaderPack.inUse();
        VertexConsumer out = buffers.getBuffer(pack ? PACK_BREATH : BREATH);
        float dim = 0.35F + 0.65F * day;
        // Packs light even what glows: too much is a lamp in Noble, too little is smoke in Complementary.
        int lit = pack ? LightTexture.pack(Math.round(8 + 7 * day), LightTexture.sky(above)) : LightTexture.FULL_BRIGHT;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        ribbons(motion, pose.last(), out, dim, lit);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (zephyr.getBlockPos().getCenter().distanceToSqr(camera) < MOTES_FROM * MOTES_FROM) {
            motes(motion, pose.last(), out, lit);
        }
        pose.popPose();
    }

    private static void ribbons(Motion motion, PoseStack.Pose at, VertexConsumer out, float shade, int lit) {
        int colour = colour(shade, 150 + 70 * motion.lively);
        for (int ribbon = 0; ribbon < RIBBONS; ribbon++) {
            for (int i = 0; i < SEGMENTS; i++) {
                ribbon(motion, ribbon, i, 1, at, out, colour, lit);
                ribbon(motion, ribbon, i, 0, at, out, colour, lit);
                ribbon(motion, ribbon, i + 1, 0, at, out, colour, lit);
                ribbon(motion, ribbon, i + 1, 1, at, out, colour, lit);
            }
        }
    }

    /** Each ribbon winds up from the dish and opens out, like a very small whirlwind. */
    private static void ribbon(Motion motion, int ribbon, int segment, int edge, PoseStack.Pose at, VertexConsumer out, int colour,
            int lit) {
        float along = (float) segment / SEGMENTS;
        float angle = motion.turn + Mth.TWO_PI * ribbon / RIBBONS - along * 3.6F;
        float sway = 0.02F * Mth.sin(motion.turn * 0.7F + along * 4);
        float radius = 0.07F + (0.2F + 0.07F * motion.lively) * along * (2 - along) + sway;
        float wide = 0.05F + 0.07F * along;
        float y = FOOT + along * HEIGHT * (0.85F + 0.25F * motion.lively) + (edge - 0.5F) * wide;
        vertex(at, Mth.cos(angle) * radius, y, Mth.sin(angle) * radius, along, edge * 0.5F, colour, lit, out);
    }

    private void motes(Motion motion, PoseStack.Pose at, VertexConsumer out, int lit) {
        eye.set(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        for (int i = 0; i < MOTES; i++) {
            float own = i * 2.4F;
            float rise = Mth.frac(motion.turn * 0.06F + i * 0.381966F);
            float angle = motion.turn * (0.6F + 0.06F * i) + own;
            float radius = 0.1F + 0.2F * rise + 0.03F * Mth.sin(motion.turn + own) + 0.08F * motion.lively * rise;
            float size = (0.014F + 0.004F * (i % 3)) * (1 + 0.4F * motion.lively);
            int colour = colour(1, 230 * Mth.sin(rise * Mth.PI));
            for (int c = 0; c < 4; c++) {
                float x = c == 0 || c == 3 ? -1 : 1;
                float y = c < 2 ? -1 : 1;
                eye.transform(corner.set(x * size, y * size, 0));
                vertex(at, Mth.cos(angle) * radius + corner.x, FOOT + rise * HEIGHT * 1.1F + corner.y, Mth.sin(angle) * radius + corner.z,
                        (x + 1) / 4, 0.75F + y / 4, colour, lit, out);
            }
        }
    }

    private static void vertex(PoseStack.Pose at, float x, float y, float z, float u, float v, int colour, int lit, VertexConsumer out) {
        out.addVertex(at, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(lit).setNormal(0, 1, 0);
    }

    private static int colour(float shade, float alpha) {
        return Mth.clamp((int) alpha, 0, 255) << 24 | (int) ((AIR >> 16 & 0xFF) * shade) << 16 | (int) ((AIR >> 8 & 0xFF) * shade) << 8
                | (int) ((AIR & 0xFF) * shade);
    }

    /** Out of the chest, over in an arc, and down into the air above the dish; or the same way back. */
    private static void drift(ZephyrBlockEntity zephyr, ZephyrBlockEntity.Seen seen, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light) {
        float t = (zephyr.getLevel().getGameTime() - seen.start() + partialTick) / ZephyrBlockEntity.DRIFT_TICKS;
        if (t <= 0 || t >= 1) {
            return;
        }
        float eased = t * t * (3 - 2 * t);
        float way = seen.drift().toChest() ? 1 - eased : eased;
        Vec3 chest = Vec3.atLowerCornerOf(seen.drift().chest().subtract(zephyr.getBlockPos())).add(0.5, 0.7, 0.5);
        Vec3 top = chest.add(HEART).scale(0.5).add(0, 0.3 + 0.12 * chest.distanceTo(HEART), 0);
        Vec3 at = chest.lerp(top, way).lerp(top.lerp(HEART, way), way);
        float size = 0.55F * Math.min(1, 5 * Math.min(t, 1 - t));
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation(way * 5));
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(seen.drift().look().toStack(1), ItemDisplayContext.GROUND, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, zephyr.getLevel(), 0);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(ZephyrBlockEntity zephyr) {
        AABB box = new AABB(zephyr.getBlockPos()).expandTowards(0, 0.3, 0);
        for (ZephyrBlockEntity.Seen seen : zephyr.seen()) {
            box = box.minmax(new AABB(seen.drift().chest()).expandTowards(0, 2, 0));
        }
        return box;
    }
}
