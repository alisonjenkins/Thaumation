package thaumation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import thaumation.block.EddyHeartBlockEntity;

/** Draws a storm and its streams. */
final class StormRenderer implements BlockEntityRenderer<EddyHeartBlockEntity> {
    private static final int SHADOW_DISTANCE = 128;
    /** Streams of a Gyre end 128 blocks from it, and must be seen from behind their end too. */
    private static final int VIEW_DISTANCE = 256;

    private record Late(StormView view, Matrix4f pose, Vec3 origin) {
    }

    private static final List<Late> LATE = new ArrayList<>();

    @Override
    public void render(EddyHeartBlockEntity storm, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (ShaderPack.shadowPass()) {
            return;
        }
        draw(Storms.updated(storm), pose.last().pose(), Vec3.atLowerCornerOf(storm.getBlockPos()), false);
        if (Storms.plain()) {
            PlainStorm.draw(storm, Mood.of(storm), pose, buffers);
            PlainStreams.draw(storm, (float) (Storms.clock() % 4096), partialTick, pose, buffers);
        }
        CallingView.draw(storm, partialTick, pose, buffers);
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
            for (EddyHeartBlockEntity storm : Storms.near(camera, SHADOW_DISTANCE)) {
                draw(Storms.updated(storm), event.getModelViewMatrix(), camera, true);
            }
        });
    }

    /** Nothing left from the last frame may be drawn: its view may be gone. */
    static void frameStarts() {
        LATE.clear();
    }

    /** Light comes after what it winds around: with a shader pack it leaves depth, and would cut holes in Rings. */
    static void shine(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || LATE.isEmpty() || ShaderPack.shadowPass()) {
            return;
        }
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch(EngineRenderer.SOLID);
        for (Late late : LATE) {
            late.view.streams().lights().forEach(light -> light.draw(late.view.camera(), late.pose, late.origin, false));
        }
        LATE.clear();
    }

    private static void draw(StormView view, Matrix4f pose, Vec3 origin, boolean shadow) {
        if (view != null) {
            view.drawn().draw(view.camera(), pose, origin, shadow);
            view.streams().items().draw(view.camera(), pose, origin, shadow);
            if (!shadow) {
                LATE.add(new Late(view, new Matrix4f(pose), origin));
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
        return CallingView.around(storm, box.minmax(Storms.streams(storm).bounds()));
    }
}
