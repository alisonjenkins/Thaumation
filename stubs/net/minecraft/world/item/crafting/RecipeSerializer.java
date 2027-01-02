package net.minecraft.world.item.crafting;

public interface RecipeSerializer<T extends net.minecraft.world.item.crafting.Recipe<?>> {
    public abstract com.mojang.serialization.MapCodec<T> codec();
    public abstract net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, T> streamCodec();
}
