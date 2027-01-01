package thaumation.menu;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** Asks the Zephyr to lay a recipe out in its crafting grid. */
public record LayOutPayload(int containerId, ResourceLocation recipe) implements CustomPacketPayload {
    public static final Type<LayOutPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "zephyr_lay_out"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LayOutPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LayOutPayload::containerId,
            ResourceLocation.STREAM_CODEC, LayOutPayload::recipe,
            LayOutPayload::new);

    public static void handle(LayOutPayload payload, IPayloadContext context) {
        payload.run(context.player());
    }

    public void run(Player player) {
        if (player.containerMenu instanceof ZephyrMenu menu && menu.containerId == containerId
                && !player.isSpectator() && menu.stillValid(player)) {
            menu.layOut(recipe);
        }
    }

    @Override
    public Type<LayOutPayload> type() {
        return TYPE;
    }
}
