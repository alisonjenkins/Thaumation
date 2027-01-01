package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.stream.StreamRingBlockEntity;

/** Draws two brass hoops that turn around what passes through them, faster the busier the stream is. */
final class RingRenderer implements BlockEntityRenderer<StreamRingBlockEntity> {
    private static final int VIEW_DISTANCE = 64;
    private static final int STUDS = 6;
    private static final EngineMesh OUTER = outer();
    private static final EngineMesh INNER = EngineParts.metal(EngineParts.BRASS).hoop(0.345F, 0.028F, 24, 5).make();
    private static final EngineMesh LIGHT = new EngineMesh.Maker().tile(2, 0, 1).hoop(0.395F, 0.014F, 24, 4).make();

    private final Matrix4f place = new Matrix4f();

    private static EngineMesh outer() {
        EngineMesh.Maker maker = EngineParts.metal(EngineParts.BRASS).hoop(0.44F, 0.035F, 28, 5);
        for (int i = 0; i < STUDS; i++) {
            maker.stud(Mth.TWO_PI * i / STUDS, 0.455F, 0.075F, 0.085F);
        }
        return maker.make();
    }

    @Override
    public void render(StreamRingBlockEntity ring, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        EddyHeartBlockEntity storm = ring.getLevel() == null || ring.heart() == null ? null
                : ring.getLevel().getBlockEntity(ring.heart()) instanceof EddyHeartBlockEntity found ? found : null;
        float turn = storm == null ? 0.4F : Storms.streams(storm).turn(ring.getBlockPos());
        float busy = storm == null ? 0 : Storms.streams(storm).busy(ring.getBlockPos());
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        Matrix4f base = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(EngineRenderer.SOLID);
        OUTER.draw(place.set(base).rotateY(turn * 0.7F).rotateX(0.35F).rotateZ(turn * 0.5F), out, light);
        INNER.draw(place.set(base).rotateX(turn).rotateY(0.9F + turn * 0.4F), out, light);
        if (storm != null) {
            LIGHT.shine(place.set(base).rotateY(turn * 0.7F).rotateX(0.35F), out, SpoutRenderer.shade(StreamShape.IDLE, 1 + 0.3F * busy));
        }
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
