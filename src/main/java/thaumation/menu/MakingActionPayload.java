package thaumation.menu;

import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** What a player wants made, agrees to, or calls off. */
public record MakingActionPayload(int containerId, Action action, int id, int amount) implements CustomPacketPayload {
    /** To plan takes the id of what can be made, to begin the serial of the plan that was shown, and to call off the id of a job. */
    public enum Action {
        PLAN, BEGIN, CALL_OFF;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Action::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Action::ordinal);
    }

    public static final Type<MakingActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "making_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MakingActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MakingActionPayload::containerId,
            Action.STREAM_CODEC, MakingActionPayload::action,
            ByteBufCodecs.VAR_INT, MakingActionPayload::id,
            ByteBufCodecs.VAR_INT, MakingActionPayload::amount,
            MakingActionPayload::new);

    public static void handle(MakingActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            payload.run(player);
        }
    }

    public void run(ServerPlayer player) {
        if (player.containerMenu instanceof EddyMenu menu && menu.containerId == containerId
                && !player.isSpectator() && menu.stillValid(player)) {
            menu.making().act(player, this);
        }
    }

    @Override
    public Type<MakingActionPayload> type() {
        return TYPE;
    }
}
