package com.mojang.blaze3d.vertex;

public interface VertexConsumer extends net.neoforged.neoforge.client.extensions.IVertexConsumerExtension {
    default public com.mojang.blaze3d.vertex.VertexConsumer setColor(float a0, float a1, float a2, float a3) { throw new AssertionError(); }
    default public void putBulkData(com.mojang.blaze3d.vertex.PoseStack.Pose a0, net.minecraft.client.renderer.block.model.BakedQuad a1, float[] a2, float a3, float a4, float a5, float a6, int[] a7, int a8, boolean a9) { throw new AssertionError(); }
    public abstract com.mojang.blaze3d.vertex.VertexConsumer addVertex(float a0, float a1, float a2);
    public abstract com.mojang.blaze3d.vertex.VertexConsumer setColor(int a0, int a1, int a2, int a3);
    public abstract com.mojang.blaze3d.vertex.VertexConsumer setNormal(float a0, float a1, float a2);
    public abstract com.mojang.blaze3d.vertex.VertexConsumer setUv(float a0, float a1);
    public abstract com.mojang.blaze3d.vertex.VertexConsumer setUv1(int a0, int a1);
    public abstract com.mojang.blaze3d.vertex.VertexConsumer setUv2(int a0, int a1);
}
