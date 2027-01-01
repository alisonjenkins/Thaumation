package net.minecraft.client.renderer.blockentity;

public interface BlockEntityRendererProvider<T extends net.minecraft.world.level.block.entity.BlockEntity> {
    public abstract net.minecraft.client.renderer.blockentity.BlockEntityRenderer<T> create(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context a0);
    public static class Context {
    }
}
