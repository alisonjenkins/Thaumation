package thaumation.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** How light and bright air are drawn, with a shader pack and without. */
final class Glow {
    /** It leaves depth: Noble paints its sky over whatever does not. */
    private static final Function<ResourceLocation, RenderType> PACK = Util.memoize(texture -> RenderType.create("thaumation_glow",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setOverlayState(RenderStateShard.OVERLAY)
                    .createCompositeState(false)));

    private Glow() {
    }

    static RenderType layer(ResourceLocation texture) {
        return ShaderPack.inUse() ? PACK.apply(texture) : RenderType.entityTranslucentEmissive(texture);
    }

    /** How bright a place is, from 0 to 1. */
    static float day(Level level, int light, float partialTick) {
        return Math.max(LightTexture.block(light), LightTexture.sky(light) * ((ClientLevel) level).getSkyDarken(partialTick)) / 15F;
    }

    /** Packs light even what glows: too much is a lamp in Noble, too little is smoke in Complementary. */
    static int lit(float day, int light) {
        return ShaderPack.inUse() ? LightTexture.pack(Math.round(11 + 4 * day), LightTexture.sky(light)) : LightTexture.FULL_BRIGHT;
    }
}
