package com.mojang.blaze3d.systems;

public class RenderSystem {
    public static com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode a0) { throw new AssertionError(); }
    public static net.minecraft.client.renderer.ShaderInstance getShader() { throw new AssertionError(); }
    public static org.joml.Matrix4f getModelViewMatrix() { throw new AssertionError(); }
    public static org.joml.Matrix4f getProjectionMatrix() { throw new AssertionError(); }
    public static void depthMask(boolean a0) { throw new AssertionError(); }
    public static final class AutoStorageIndexBuffer {
        public com.mojang.blaze3d.vertex.VertexFormat.IndexType type() { throw new AssertionError(); }
        public void bind(int a0) { throw new AssertionError(); }
    }
}
