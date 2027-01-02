package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import thaumation.Thaumation;
import thaumation.block.BrassMooringBlockEntity;

/** Draws the runes that drift around a Runed Mooring and never keep quite still. */
final class RunedMooringRenderer implements BlockEntityRenderer<BrassMooringBlockEntity> {
    private static final ResourceLocation RUNES = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/runes.png");
    private static final int VIEW_DISTANCE = 48;
    private static final int LETTERS = 8;
    private static final int ROW = 4;
    private static final float HALF_WIDE = 0.07F;
    private static final float HALF_HIGH = 0.14F;
    private static final float AWAY = 0.44F;
    private static final int EMPTY = 0x9A7FD0;
    private static final int FULL = 0xD9C2FF;

    @Override
    public void render(BrassMooringBlockEntity mooring, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!mooring.runed() || mooring.getLevel() == null || ShaderPack.shadowPass()) {
            return;
        }
        int seed = (int) (mooring.getBlockPos().asLong() * 0x9E3779B97F4A7C15L >>> 40);
        float time = (float) (Storms.clock() % 4096) + seed % 64;
        boolean full = mooring.full();
        int around = LevelRenderer.getLightColor(mooring.getLevel(), mooring.getBlockPos());
        int lit = Glow.lit(Glow.day(mooring.getLevel(), around, partialTick), around);
        VertexConsumer out = buffers.getBuffer(Glow.layer(RUNES));
        PoseStack.Pose at = pose.last();
        for (int i = 0; i < 2 * ROW; i++) {
            int row = i / ROW;
            float restless = 0.13F * Mth.sin(time * (0.9F + 0.17F * i) + i * 2.4F);
            float angle = Mth.TWO_PI * (i % ROW + 0.5F * row) / ROW + (row == 0 ? 0.16F : -0.11F) * time + restless;
            float high = 0.34F + 0.27F * row + 0.03F * Mth.sin(time * (1.3F + 0.11F * i) + i);
            float shine = (full ? 0.8F : 0.4F) * (0.8F + 0.2F * Mth.sin(time * (1.7F + 0.23F * i) + 3 * i));
            letter(at, out, (seed + i * 3) % LETTERS, angle, high, lit, Math.round(255 * shine) << 24 | (full ? FULL : EMPTY));
        }
    }

    /** Upright, with its back to the post. */
    private static void letter(PoseStack.Pose at, VertexConsumer out, int letter, float angle, float high, int lit, int colour) {
        float x = Mth.cos(angle);
        float z = Mth.sin(angle);
        for (int k = 0; k < 4; k++) {
            float side = k == 0 || k == 3 ? -1 : 1;
            float up = k < 2 ? -1 : 1;
            out.addVertex(at, 0.5F + x * AWAY + z * side * HALF_WIDE, high + up * HALF_HIGH, 0.5F + z * AWAY - x * side * HALF_WIDE).setColor(colour)
                    .setUv((letter + (side + 1) / 2) / LETTERS, up < 0 ? 0.25F : 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(0, 1, 0);
        }
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
