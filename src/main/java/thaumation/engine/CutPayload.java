package thaumation.engine;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** The shape that a player wants stone cut into. It names the recipe, as its place in a list may differ on the server. */
public record CutPayload(int containerId, ResourceLocation recipe) implements CustomPacketPayload {
    public static final Type<CutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "engine_cut"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CutPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CutPayload::containerId,
            ResourceLocation.STREAM_CODEC, CutPayload::recipe,
            CutPayload::new);

    public static void handle(CutPayload payload, IPayloadContext context) {
        payload.run(context.player());
    }

    public void run(Player player) {
        if (player.containerMenu instanceof EngineMenu menu && menu.containerId == containerId
                && !player.isSpectator() && menu.stillValid(player)) {
            menu.cut(recipe);
        }
    }

    @Override
    public Type<CutPayload> type() {
        return TYPE;
    }
}
