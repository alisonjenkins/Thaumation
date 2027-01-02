package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import thaumation.Thaumation;
import thaumation.oven.OvenBlockEntity;

/** Draws a whole Oven. Its 27 blocks are only there to be touched. */
final class OvenRenderer implements BlockEntityRenderer<OvenBlockEntity> {
    private static final int VIEW_DISTANCE = 96;
    private static final double DISH_FROM = 48;
    private static final RenderType BODY = RenderType.entityCutout(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/oven.png"));
    private static final RenderType FLAME = RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
    private static final ResourceLocation FLAMES = ResourceLocation.withDefaultNamespace("block/campfire_fire");
    private static final int EMBER = 0xFF9A3C;
    private static final float DISH_SIZE = 0.6F;

    @Override
    public void render(OvenBlockEntity oven, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = oven.getLevel();
        if (level == null) {
            return;
        }
        BlockPos fire = oven.getBlockPos();
        int around = LightTexture.pack(0, 0);
        for (BlockPos near : new BlockPos[] {fire.above(2), fire.relative(oven.front(), 2)}) {
            int there = LevelRenderer.getLightColor(level, near);
            around = LightTexture.pack(Math.max(LightTexture.block(around), LightTexture.block(there)), Math.max(LightTexture.sky(around), LightTexture.sky(there)));
        }
        float heat = oven.heat(partialTick);
        float time = (level.getGameTime() % 24000 + partialTick) / 20 + fire.getX() * 3 + fire.getZ() * 7;
        pose.pushPose();
        pose.translate(0.5, -1, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - oven.front().toYRot()));
        Matrix4f base = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(BODY);
        OvenParts.BODY.draw(base, out, around);
        // Slow and slight, as embers breathe.
        float glow = heat * (0.94F + 0.04F * Mth.sin(time * 2.3F) + 0.02F * Mth.sin(time * 5.1F));
        OvenParts.THROAT.shine(base, out, ember(0.05F + 0.85F * glow));
        OvenParts.FIRE.shine(base, out, ember(0.05F + 0.95F * glow));
        OvenParts.SHAFT.shine(base, out, ember(0.04F + 0.8F * glow));
        if (heat > 0.5F) {
            flames(pose.last(), buffers.getBuffer(FLAME), (heat - 0.5F) * 2);
        }
        if (!oven.dish().isEmpty() && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().closerThan(fire.getCenter(), DISH_FROM)) {
            pose.translate(-1.02, 1.27, -1.25);
            pose.mulPose(Axis.YP.rotation(0.45F));
            pose.scale(DISH_SIZE, DISH_SIZE, DISH_SIZE);
            Minecraft.getInstance().getItemRenderer().renderStatic(oven.dish(), ItemDisplayContext.FIXED, around, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        }
        pose.popPose();
    }

    private static int ember(float k) {
        float shine = Math.min(1, k);
        return 0xFF000000 | (int) ((EMBER >> 16 & 255) * shine) << 16 | (int) ((EMBER >> 8 & 255) * shine * (0.5F + 0.5F * shine)) << 8
                | (int) ((EMBER & 255) * shine * shine);
    }

    /** Two flames that cross, which grow out of the bed of the fire. */
    private static void flames(PoseStack.Pose at, VertexConsumer out, float size) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(FLAMES);
        float high = 0.62F * size;
        for (int i = 0; i < 2; i++) {
            float x = 0.28F;
            float z = i == 0 ? 0.28F : -0.28F;
            corner(at, out, -x, high, -z, sprite.getU0(), sprite.getV0());
            corner(at, out, -x, 0, -z, sprite.getU0(), sprite.getV1());
            corner(at, out, x, 0, z, sprite.getU1(), sprite.getV1());
            corner(at, out, x, high, z, sprite.getU1(), sprite.getV0());
        }
    }

    private static void corner(PoseStack.Pose at, VertexConsumer out, float x, float y, float z, float u, float v) {
        out.addVertex(at, x, OvenParts.MOUTH_FLOOR + y, z - 0.85F).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(OvenBlockEntity oven) {
        return AABB.ofSize(Vec3.atCenterOf(oven.getBlockPos()), 3.1, 3.1, 3.1);
    }
}
