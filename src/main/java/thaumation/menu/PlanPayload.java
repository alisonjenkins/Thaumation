package thaumation.menu;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** How the storm would make what a player asked for, or what became of it. */
public record PlanPayload(int containerId, int serial, int id, int amount, Answer answer, List<Line> lines) implements CustomPacketPayload {
    public enum Answer {
        READY, MISSING, NO_WAY, TOO_LARGE,
        /** The player agreed, and it has begun. */
        BEGUN,
        /** The storm has too much to do already. */
        BUSY,
        /** What the plan counted on is gone, so there will be another. */
        CHANGED;

        private static final IntFunction<Answer> BY_ID = ByIdMap.continuous(Answer::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Answer> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Answer::ordinal);
    }

    public enum Part {
        LACKS, MAKES, TAKES;

        private static final IntFunction<Part> BY_ID = ByIdMap.continuous(Part::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Part> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Part::ordinal);
    }

    /** @param where at which device it is made, or empty */
    public record Line(Part part, ItemStack stack, long count, Component where) {
        static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                Part.STREAM_CODEC, Line::part,
                ItemStack.STREAM_CODEC, Line::stack,
                ByteBufCodecs.VAR_LONG, Line::count,
                ComponentSerialization.STREAM_CODEC, Line::where,
                Line::new);
    }

    public static final Type<PlanPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "plan"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlanPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlanPayload::containerId,
            ByteBufCodecs.VAR_INT, PlanPayload::serial,
            ByteBufCodecs.VAR_INT, PlanPayload::id,
            ByteBufCodecs.VAR_INT, PlanPayload::amount,
            Answer.STREAM_CODEC, PlanPayload::answer,
            Line.STREAM_CODEC.apply(ByteBufCodecs.list()), PlanPayload::lines,
            PlanPayload::new);

    public static void handle(PlanPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof EddyMenu menu && menu.containerId == payload.containerId) {
            menu.making().receive(payload);
        }
    }

    @Override
    public Type<PlanPayload> type() {
        return TYPE;
    }
}
