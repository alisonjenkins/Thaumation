package visstorm.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import visstorm.block.StormBlockEntity;

/** Draws the finished vertices of a storm with the game's own shaders, so light, fog and shader packs apply. */
final class StormRenderer implements BlockEntityRenderer<StormBlockEntity> {
    private static final int VIEW_DISTANCE = 128;

    @Override
    public void render(StormBlockEntity storm, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        StormView view = Storms.updated(storm);
        if (view == null || view.quads() == 0) {
            return;
        }
        BlockPos pos = storm.getBlockPos();
        Vec3 camera = view.camera();
        // The vertices are relative to the main camera, as fog needs; undo that for the pose, which starts at the block.
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose())
                .translate((float) (camera.x - pos.getX()), (float) (camera.y - pos.getY()), (float) (camera.z - pos.getZ()));
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        boolean shadow = ShaderPack.shadowPass();
        for (StormView.Batch batch : view.batches()) {
            if (shadow && Capture.isGlint(batch.layer())) {
                continue;
            }
            batch.layer().setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, modelView, RenderSystem.getProjectionMatrix(),
                        Minecraft.getInstance().getWindow());
                shader.apply();
                BufferUploader.invalidate();
                view.bind(shader.getVertexFormat());
                indices.bind(view.quads() * 6);
                VertexFormat.IndexType type = indices.type();
                GlStateManager._drawElements(VertexFormat.Mode.QUADS.asGLMode, batch.quads() * 6, type.asGLType,
                        (long) batch.firstQuad() * 6 * type.bytes);
                shader.clear();
            }
            batch.layer().clearRenderState();
        }
        BufferUploader.invalidate();
    }

    @Override
    public boolean shouldRenderOffScreen(StormBlockEntity storm) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(StormBlockEntity storm) {
        StormView view = Storms.view(storm);
        return view == null ? new AABB(storm.getBlockPos()).inflate(8) : view.bounds();
    }
}
