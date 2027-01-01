package net.minecraft.client.renderer;

public abstract class RenderType extends net.minecraft.client.renderer.RenderStateShard {
    public boolean sortOnUpload() { throw new AssertionError(); }
    public com.mojang.blaze3d.vertex.VertexFormat format() { throw new AssertionError(); }
    public com.mojang.blaze3d.vertex.VertexFormat.Mode mode() { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType entityCutout(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType entityTranslucentEmissive(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType eyes(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public static net.minecraft.client.renderer.RenderType.CompositeRenderType create(java.lang.String a0, com.mojang.blaze3d.vertex.VertexFormat a1, com.mojang.blaze3d.vertex.VertexFormat.Mode a2, int a3, boolean a4, boolean a5, net.minecraft.client.renderer.RenderType.CompositeState a6) { throw new AssertionError(); }
    static final class CompositeRenderType extends net.minecraft.client.renderer.RenderType {
    }
    public static final class CompositeState {
        public static net.minecraft.client.renderer.RenderType.CompositeState.CompositeStateBuilder builder() { throw new AssertionError(); }
        public static class CompositeStateBuilder {
            public net.minecraft.client.renderer.RenderType.CompositeState createCompositeState(boolean a0) { throw new AssertionError(); }
            public net.minecraft.client.renderer.RenderType.CompositeState.CompositeStateBuilder setCullState(net.minecraft.client.renderer.RenderStateShard.CullStateShard a0) { throw new AssertionError(); }
            public net.minecraft.client.renderer.RenderType.CompositeState.CompositeStateBuilder setOverlayState(net.minecraft.client.renderer.RenderStateShard.OverlayStateShard a0) { throw new AssertionError(); }
            public net.minecraft.client.renderer.RenderType.CompositeState.CompositeStateBuilder setShaderState(net.minecraft.client.renderer.RenderStateShard.ShaderStateShard a0) { throw new AssertionError(); }
            public net.minecraft.client.renderer.RenderType.CompositeState.CompositeStateBuilder setTextureState(net.minecraft.client.renderer.RenderStateShard.EmptyTextureStateShard a0) { throw new AssertionError(); }
            public net.minecraft.client.renderer.RenderType.CompositeState.CompositeStateBuilder setTransparencyState(net.minecraft.client.renderer.RenderStateShard.TransparencyStateShard a0) { throw new AssertionError(); }
        }
    }
}
