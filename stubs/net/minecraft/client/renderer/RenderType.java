package net.minecraft.client.renderer;

public abstract class RenderType extends net.minecraft.client.renderer.RenderStateShard {
    public boolean sortOnUpload() { throw new AssertionError(); }
    public com.mojang.blaze3d.vertex.VertexFormat format() { throw new AssertionError(); }
    public com.mojang.blaze3d.vertex.VertexFormat.Mode mode() { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType entityCutout(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType entityTranslucentEmissive(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType eyes(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
}
