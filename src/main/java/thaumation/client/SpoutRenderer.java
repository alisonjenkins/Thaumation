package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.stream.Sigil;
import thaumation.stream.SpoutBlock;
import thaumation.stream.Flow;
import thaumation.stream.SpoutBlockEntity;

/** Draws the light in a Spout's collar, its Sigil in the air beside it, and the amber lamp of one that waits. */
final class SpoutRenderer implements BlockEntityRenderer<SpoutBlockEntity> {
    private static final int VIEW_DISTANCE = 64;
    private static final int AMBER_SIGN = 0xFFB84D;
    private static final float SIGN = 0.23F;
    private static final float AWAY = 0.5F;
    private static final float LAMP_OUT = 0.5F;
    private static final EngineMesh BESIDE = collar(0.134F, 9.5F / 16, 11.2F / 16);
    private static final EngineMesh ABOVE = collar(0.15F, 6.5F / 16, 9.6F / 16);
    private static final EngineMesh LAMP = new EngineMesh.Maker().tile(2, 0, 1).bar('y', 0, 0.05F, -0.06F, 0, 0, 0, 0, 4, false)
            .bar('y', 0.05F, 0, 0, 0.06F, 0, 0, 0, 4, false).make();
    private static final ResourceLocation RUNES = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/rune_ring.png");
    private static final float BURST_TICKS = 19;
    private static final float MOUTH = 0.97F;
    private static final Map<Sigil, ResourceLocation> SIGNS = new EnumMap<>(Sigil.class);

    static {
        for (Sigil sigil : Sigil.values()) {
            SIGNS.put(sigil, ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/entity/sigil_" + sigil.getSerializedName() + ".png"));
        }
    }

    private final Matrix4f place = new Matrix4f();

    private static EngineMesh collar(float radius, float from, float to) {
        return new EngineMesh.Maker().tile(2, 0, 1).bar('y', radius, radius, from, to, 0, 0, 0, 8, false).make();
    }

    @Override
    public void render(SpoutBlockEntity spout, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Sigil sigil = spout.sigil();
        if (spout.getLevel() == null || !(spout.getBlockState().getBlock() instanceof SpoutBlock)) {
            return;
        }
        float time = (float) (Storms.clock() % 4096) + (spout.getBlockPos().asLong() & 63);
        boolean waits = spout.waitsFor().calls();
        float beat = waits ? 0.55F + 0.45F * Mth.sin(time * 4) : 1;
        Direction facing = spout.getBlockState().getValue(SpoutBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        VertexConsumer solid = buffers.getBuffer(EngineRenderer.SOLID);
        Matrix4f base = pose.last().pose();
        (facing == Direction.DOWN ? ABOVE : BESIDE).shine(base, solid, shade(waits || sigil == null ? SpoutBlockEntity.AMBER : sigil.colour(), 0.8F + 0.5F * beat));
        if (!ShaderPack.shadowPass()) {
            Vec3 away = away(spout, facing);
            float bob = 0.03F * Mth.sin(time * 1.7F);
            if (waits) {
                float size = 1 + 0.5F * beat;
                place.set(base).translate((float) away.x * LAMP_OUT, 0.42F, (float) away.z * LAMP_OUT).scale(size);
                LAMP.shine(place, solid, shade(SpoutBlockEntity.AMBER, 0.9F + 0.4F * beat));
            }
            if (sigil != null) {
                pose.pushPose();
                pose.translate(away.x, 0.68 + bob, away.z);
                sign(spout, SIGNS.get(sigil), waits ? AMBER_SIGN : sigil.colour(), time, partialTick, pose, buffers);
                pose.popPose();
                burst(spout, sigil.colour(), partialTick, pose, buffers);
            }
        }
        pose.popPose();
    }

    /** The Sigil hangs on the side away from what the Spout feeds, or towards the viewer if that is below. */
    private static Vec3 away(SpoutBlockEntity spout, Direction facing) {
        if (facing != Direction.DOWN) {
            return Vec3.atLowerCornerOf(facing.getNormal()).scale(-AWAY);
        }
        Vec3 viewer = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(spout.getBlockPos().getCenter());
        return viewer.multiply(1, 0, 1).normalize().scale(AWAY);
    }

    private static void sign(SpoutBlockEntity spout, ResourceLocation texture, int colour, float time, float partialTick, PoseStack pose,
            MultiBufferSource buffers) {
        int around = LevelRenderer.getLightColor(spout.getLevel(), spout.getBlockPos());
        int lit = Glow.lit(Glow.day(spout.getLevel(), around, partialTick), around);
        pose.pushPose();
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        pose.mulPose(Axis.YP.rotation(0.35F * Mth.sin(time * 0.9F)));
        PoseStack.Pose at = pose.last();
        VertexConsumer out = buffers.getBuffer(Glow.layer(texture));
        for (int i = 0; i < 4; i++) {
            float x = i == 0 || i == 3 ? -1 : 1;
            float y = i < 2 ? -1 : 1;
            out.addVertex(at, x * SIGN, y * SIGN, 0).setColor(0xFF000000 | colour).setUv((x + 1) / 2, (1 - y) / 2)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(0, 1, 0);
        }
        pose.popPose();
    }

    /** A ring of runes that opens and fades at its mouth whenever something passes through. */
    private static void burst(SpoutBlockEntity spout, int colour, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        if (spout.heart() == null || !(spout.getLevel().getBlockEntity(spout.heart()) instanceof EddyHeartBlockEntity storm)) {
            return;
        }
        Flow flow = storm.flow();
        float q = (float) flow.sincePassed(spout.getBlockPos(), partialTick) / BURST_TICKS;
        if (q < 0 || q >= 1) {
            return;
        }
        float size = 0.35F + (1 - (1 - q) * (1 - q) * (1 - q)) * 0.95F;
        int alpha = Math.round(255 * Math.min(1, 1.3F * (1 - q) * (1 - q)));
        int around = LevelRenderer.getLightColor(spout.getLevel(), spout.getBlockPos());
        int lit = Glow.lit(Glow.day(spout.getLevel(), around, partialTick), around);
        pose.pushPose();
        pose.translate(0, MOUTH, 0);
        pose.mulPose(Axis.YP.rotation(-q * 0.6F));
        PoseStack.Pose at = pose.last();
        VertexConsumer out = buffers.getBuffer(Glow.layer(RUNES));
        for (int i = 0; i < 4; i++) {
            float x = i < 2 ? -1 : 1;
            float z = i == 0 || i == 3 ? -1 : 1;
            out.addVertex(at, x * size, 0, z * size).setColor(alpha << 24 | colour).setUv((x + 1) / 2, (z + 1) / 2)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(0, 1, 0);
        }
        pose.popPose();
    }

    private static int part(int colour, float k) {
        return Math.min(0xFF, (int) ((colour & 0xFF) * k));
    }

    static int shade(int colour, float k) {
        return 0xFF000000 | part(colour >> 16, k) << 16 | part(colour >> 8, k) << 8 | part(colour, k);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(SpoutBlockEntity spout) {
        return new AABB(spout.getBlockPos()).inflate(1);
    }
}
