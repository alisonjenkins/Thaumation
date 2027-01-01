package net.minecraft.client.renderer.blockentity;

public interface BlockEntityRenderer<T extends net.minecraft.world.level.block.entity.BlockEntity> extends net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<T> {
    default public boolean shouldRenderOffScreen(T a0) { throw new AssertionError(); }
    default public int getViewDistance() { throw new AssertionError(); }
    public abstract void render(T a0, float a1, com.mojang.blaze3d.vertex.PoseStack a2, net.minecraft.client.renderer.MultiBufferSource a3, int a4, int a5);
}
