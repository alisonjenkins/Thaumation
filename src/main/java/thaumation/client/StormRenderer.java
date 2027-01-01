package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import thaumation.block.EddyHeartBlockEntity;

/** Draws a storm and its streams. */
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
            PlainStreams.draw(storm, (float) (Storms.clock() % 4096), partialTick, pose, buffers);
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

    private static void draw(StormView view, Matrix4f pose, Vec3 origin, boolean shadow) {
        if (view != null) {
            view.drawn().draw(view.camera(), pose, origin, shadow);
            view.streams().items().draw(view.camera(), pose, origin, shadow);
            if (!shadow) {
                view.streams().lights().forEach(light -> light.draw(view.camera(), pose, origin, false));
            }
        }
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
        AABB box = view == null ? new AABB(storm.getBlockPos()).inflate(8) : view.bounds();
        return box.minmax(Storms.streams(storm).bounds());
    }
}
