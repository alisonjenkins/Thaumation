package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import thaumation.block.EddyHeartBlockEntity;

/** Draws the finished vertices of a storm with the game's own shaders, so light, fog and shader packs apply. */
final class StormRenderer implements BlockEntityRenderer<EddyHeartBlockEntity> {
    private static final int VIEW_DISTANCE = 128;

    @Override
    public void render(EddyHeartBlockEntity storm, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (ShaderPack.shadowPass()) {
            return;
        }
        draw(Storms.updated(storm), pose.last().pose(), Vec3.atLowerCornerOf(storm.getBlockPos()), false);
        if (Storms.plain()) {
            PlainStorm.draw(storm, Storms.clock(), pose, buffers);
        }
    }

    /**
     * Iris with Sodium never asks block entities for shadows, but does send this event for each layer of its shadow
     * terrain. A pack decides about these shadows as it does for dropped items, which the contents look like.
     */
    static void castShadows(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS || !ShaderPack.shadowPass()
                || !ShaderPack.entityShadows()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        ShaderPack.outsideTerrain(() -> {
            for (EddyHeartBlockEntity storm : Storms.near(camera, VIEW_DISTANCE)) {
                draw(Storms.updated(storm), event.getModelViewMatrix(), camera, true);
            }
        });
    }

    /** The pose is one that starts at the given origin. */
    private static void draw(StormView view, Matrix4f pose, Vec3 origin, boolean shadow) {
        if (view == null || view.quads() == 0) {
            return;
        }
        // The vertices are relative to the main camera, as fog needs.
        Vec3 offset = view.camera().subtract(origin);
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose)
                .translate((float) offset.x, (float) offset.y, (float) offset.z);
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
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
    public boolean shouldRenderOffScreen(EddyHeartBlockEntity storm) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(EddyHeartBlockEntity storm) {
        StormView view = Storms.view(storm);
        return view == null ? new AABB(storm.getBlockPos()).inflate(8) : view.bounds();
    }
}
