package net.minecraft.client.renderer;

public abstract class RenderStateShard {
    public static net.minecraft.client.renderer.RenderStateShard.CullStateShard NO_CULL;
    public static net.minecraft.client.renderer.RenderStateShard.OverlayStateShard OVERLAY;
    public static net.minecraft.client.renderer.RenderStateShard.ShaderStateShard RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER;
    public static net.minecraft.client.renderer.RenderStateShard.TransparencyStateShard TRANSLUCENT_TRANSPARENCY;
    public void clearRenderState() { throw new AssertionError(); }
    public void setupRenderState() { throw new AssertionError(); }
    public static class BooleanStateShard extends net.minecraft.client.renderer.RenderStateShard {
    }
    public static class CullStateShard extends net.minecraft.client.renderer.RenderStateShard.BooleanStateShard {
    }
    public static class EmptyTextureStateShard extends net.minecraft.client.renderer.RenderStateShard {
    }
    public static class OverlayStateShard extends net.minecraft.client.renderer.RenderStateShard.BooleanStateShard {
    }
    public static class ShaderStateShard extends net.minecraft.client.renderer.RenderStateShard {
    }
    public static class TextureStateShard extends net.minecraft.client.renderer.RenderStateShard.EmptyTextureStateShard {
        public TextureStateShard(net.minecraft.resources.ResourceLocation a0, boolean a1, boolean a2) { }
    }
    public static class TransparencyStateShard extends net.minecraft.client.renderer.RenderStateShard {
    }
}
