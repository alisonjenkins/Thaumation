package net.minecraft.client.renderer;

public interface MultiBufferSource {
    public abstract com.mojang.blaze3d.vertex.VertexConsumer getBuffer(net.minecraft.client.renderer.RenderType a0);
    public static class BufferSource implements net.minecraft.client.renderer.MultiBufferSource {
        public com.mojang.blaze3d.vertex.VertexConsumer getBuffer(net.minecraft.client.renderer.RenderType a0) { throw new AssertionError(); }
        public void endBatch(net.minecraft.client.renderer.RenderType a0) { throw new AssertionError(); }
    }
}
