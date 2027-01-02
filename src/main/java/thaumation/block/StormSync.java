package thaumation.block;

import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import thaumation.calling.CallingEventPayload;
import thaumation.calling.CallingPayload;
import thaumation.engine.CutPayload;
import thaumation.menu.EddyAmountsPayload;
import thaumation.menu.ElsewherePayload;
import thaumation.menu.JobsPayload;
import thaumation.menu.LayOutPayload;
import thaumation.menu.MakeablePayload;
import thaumation.menu.MakingActionPayload;
import thaumation.menu.PlanPayload;
import thaumation.menu.SearchActionPayload;
import thaumation.menu.ZephyrKindsPayload;
import thaumation.stream.MovingPayload;
import thaumation.stream.StretchesPayload;
import thaumation.zephyr.StirPayload;

public final class StormSync {
    private StormSync() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(StormItemsPayload.TYPE, StormItemsPayload.STREAM_CODEC, StormItemsPayload::handle)
                .playToClient(CallingPayload.TYPE, CallingPayload.STREAM_CODEC, CallingPayload::handle)
                .playToClient(CallingEventPayload.TYPE, CallingEventPayload.STREAM_CODEC, CallingEventPayload::handle)
                .playToClient(StormStatePayload.TYPE, StormStatePayload.STREAM_CODEC, StormStatePayload::handle)
                .playToClient(ElsewherePayload.TYPE, ElsewherePayload.STREAM_CODEC, ElsewherePayload::handle)
                .playToClient(MakeablePayload.TYPE, MakeablePayload.STREAM_CODEC, MakeablePayload::handle)
                .playToClient(JobsPayload.TYPE, JobsPayload.STREAM_CODEC, JobsPayload::handle)
                .playToClient(PlanPayload.TYPE, PlanPayload.STREAM_CODEC, PlanPayload::handle)
                .playToServer(MakingActionPayload.TYPE, MakingActionPayload.STREAM_CODEC, MakingActionPayload::handle)
                .playToClient(EddyAmountsPayload.TYPE, EddyAmountsPayload.STREAM_CODEC, EddyAmountsPayload::handle)
                .playToServer(SearchActionPayload.TYPE, SearchActionPayload.STREAM_CODEC, SearchActionPayload::handle)
                .playToClient(ZephyrKindsPayload.TYPE, ZephyrKindsPayload.STREAM_CODEC, ZephyrKindsPayload::handle)
                .playToServer(LayOutPayload.TYPE, LayOutPayload.STREAM_CODEC, LayOutPayload::handle)
                .playToServer(CutPayload.TYPE, CutPayload.STREAM_CODEC, CutPayload::handle)
                .playToClient(StirPayload.TYPE, StirPayload.STREAM_CODEC, StirPayload::handle)
                .playToClient(StretchesPayload.TYPE, StretchesPayload.STREAM_CODEC, StretchesPayload::handle)
                .playToClient(MovingPayload.TYPE, MovingPayload.STREAM_CODEC, MovingPayload::handle);
    }

    /** Contents can outgrow the chunk packet, so they follow it in packets of their own. */
    public static void chunkSent(ChunkWatchEvent.Sent event) {
        event.getChunk().getBlockEntities().values().forEach(entity -> {
            if (entity instanceof EddyHeartBlockEntity storm) {
                storm.sendAllTo(event.getPlayer());
            }
        });
    }
}
