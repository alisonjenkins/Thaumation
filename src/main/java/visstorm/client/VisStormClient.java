package visstorm.client;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import visstorm.VisStorm;

@Mod(value = VisStorm.ID, dist = Dist.CLIENT)
public final class VisStormClient {
    public VisStormClient(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(VisStorm.STORM_ENTITY.get(), context -> new StormRenderer()));
        bus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) manager -> Storms.forget()));
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event) -> Storms.frameStarts());
        NeoForge.EVENT_BUS.addListener(StormRenderer::castShadows);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> Storms.forget());
    }
}
