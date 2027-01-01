package thaumation.block;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import thaumation.Thaumation;

public final class StormSync {
    private StormSync() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(StormItemsPayload.TYPE, StormItemsPayload.STREAM_CODEC, StormItemsPayload::handle);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Thaumation.EDDY_HEART_ENTITY.get(), (storm, side) -> storm.items());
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
