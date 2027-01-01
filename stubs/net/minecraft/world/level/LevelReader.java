package net.minecraft.world.level;

public interface LevelReader extends net.minecraft.world.level.BlockAndTintGetter, net.minecraft.world.level.CollisionGetter, net.minecraft.world.level.SignalGetter, net.minecraft.world.level.biome.BiomeManager.NoiseBiomeSource, net.neoforged.neoforge.common.extensions.ILevelReaderExtension {
    public abstract net.minecraft.core.RegistryAccess registryAccess();
    public abstract net.minecraft.world.flag.FeatureFlagSet enabledFeatures();
}
