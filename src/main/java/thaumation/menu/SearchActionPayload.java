package thaumation.menu;

import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** What a player wants done. Storing ignores the kind, as it stores what the cursor holds. */
public record SearchActionPayload(int containerId, Action action, int kind) implements CustomPacketPayload {
    public static final int NO_KIND = -1;

    public enum Action {
        TAKE_STACK, TAKE_ONE, TAKE_TO_INVENTORY, STORE_STACK, STORE_ONE;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Action::ordinal, values(), ByIdMap.OutOfBoundsStrategy.WRAP);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Action::ordinal);
    }

    public static final Type<SearchActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "eddy_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SearchActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SearchActionPayload::containerId,
            Action.STREAM_CODEC, SearchActionPayload::action,
            ByteBufCodecs.VAR_INT, SearchActionPayload::kind,
            SearchActionPayload::new);

    public static void handle(SearchActionPayload payload, IPayloadContext context) {
        payload.run(context.player());
    }

    public void run(Player player) {
        if (player.containerMenu instanceof SearchMenu menu && menu.containerId == containerId
                && !player.isSpectator() && menu.stillValid(player)) {
            menu.act(action, kind);
        }
    }

    @Override
    public Type<SearchActionPayload> type() {
        return TYPE;
    }
}
