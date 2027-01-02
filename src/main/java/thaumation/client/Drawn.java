package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL33C;

/** Finished vertices on the graphics card, drawn with the game's own shaders, so light, fog and shader packs apply. */
final class Drawn {
    /** A run of finished vertices that one draw call handles. */
    /** A sheer one never hides what is drawn after it, whatever its layer says. */
    record Batch(RenderType layer, int firstQuad, int quads, boolean sheer) {
        Batch(RenderType layer, int firstQuad, int quads) {
            this(layer, firstQuad, quads, false);
        }
    }

    private final GpuBuffer buffer = new GpuBuffer(GL33C.GL_DYNAMIC_COPY);
    private final Map<VertexFormat, Integer> arrays = new IdentityHashMap<>();
    private List<Batch> batches = List.of();
    private int quads;
    private boolean blends = true;

    void plan(List<Batch> batches, int quads) {
        this.batches = batches;
        this.quads = quads;
        if (quads > 0 && buffer.reserve((long) quads * 4 * Layout.STRIDE, false)) {
            forgetArrays();
        }
    }

    int quads() {
        return quads;
    }

    /** Whether what was last drawn let things behind it show through. Some packs cannot do that. */
    boolean blends() {
        return blends;
    }

    int calls() {
        return batches.size();
    }

    int buffer() {
        return buffer.id();
    }

    /** The vertices are relative to the main camera, as fog needs; the pose is one that starts at the given origin. */
    void draw(Vec3 camera, Matrix4f pose, Vec3 origin, boolean shadow) {
        if (quads == 0) {
            return;
        }
        Vec3 offset = camera.subtract(origin);
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose)
                .translate((float) offset.x, (float) offset.y, (float) offset.z);
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        for (Batch batch : batches) {
            if (shadow && Capture.isGlint(batch.layer())) {
                continue;
            }
            batch.layer().setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, modelView, RenderSystem.getProjectionMatrix(),
                        Minecraft.getInstance().getWindow());
                shader.apply();
                blends = Gpu.blends();
                BufferUploader.invalidate();
                bind(shader.getVertexFormat());
                indices.bind(quads * 6);
                VertexFormat.IndexType type = indices.type();
                boolean sheer = blends && batch.sheer();
                if (sheer) {
                    RenderSystem.depthMask(false);
                }
                GlStateManager._drawElements(VertexFormat.Mode.QUADS.asGLMode, batch.quads() * 6, type.asGLType,
                        (long) batch.firstQuad() * 6 * type.bytes);
                if (sheer) {
                    RenderSystem.depthMask(true);
                }
                shader.clear();
            }
            batch.layer().clearRenderState();
        }
        Gpu.releaseArray();
    }

    private void bind(VertexFormat format) {
        Integer array = arrays.get(format);
        if (array != null) {
            GlStateManager._glBindVertexArray(array);
            return;
        }
        arrays.put(format, Gpu.freshArray(0));
        Layout.attach(format, buffer.id());
    }

    private void forgetArrays() {
        arrays.values().forEach(GlStateManager::_glDeleteVertexArrays);
        arrays.clear();
    }

    void free() {
        buffer.free();
        forgetArrays();
    }
}
