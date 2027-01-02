package thaumation.client;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import thaumation.Thaumation;
import thaumation.block.EssentiaEngineBlock;
import thaumation.block.OvenPartBlock;

@Mod(value = Thaumation.ID, dist = Dist.CLIENT)
public final class ThaumationClient {
    public ThaumationClient(IEventBus bus) {
        PartSight sight = new PartSight();
        EssentiaEngineBlock.sight = sight;
        OvenPartBlock.sight = sight;
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(Thaumation.EDDY_HEART_ENTITY.get(), context -> new StormRenderer());
            event.registerBlockEntityRenderer(Thaumation.BRASS_MOORING_ENTITY.get(), context -> new RunedMooringRenderer());
            event.registerBlockEntityRenderer(Thaumation.ESSENTIA_ENGINE_ENTITY.get(), context -> new EngineRenderer());
            event.registerBlockEntityRenderer(Thaumation.OVEN_ENTITY.get(), context -> new OvenRenderer());
            event.registerBlockEntityRenderer(Thaumation.STREAM_RING_ENTITY.get(), context -> new RingRenderer());
            event.registerBlockEntityRenderer(Thaumation.SPOUT_ENTITY.get(), context -> new SpoutRenderer());
            event.registerBlockEntityRenderer(Thaumation.ZEPHYR_ENTITY.get(), context -> new ZephyrRenderer());
        });
        bus.addListener((RegisterMenuScreensEvent event) -> {
            event.register(Thaumation.EDDY_MENU.get(), EddyScreen::new);
            event.register(Thaumation.ENGINE_MENU.get(), EngineScreen::new);
            event.register(Thaumation.SPOUT_MENU.get(), SpoutScreen::new);
            event.register(Thaumation.ZEPHYR_MENU.get(), ZephyrScreen::new);
        });
        bus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) manager -> Storms.forget()));
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event) -> {
            StormRenderer.frameStarts();
            Storms.frameStarts();
            Frames.next();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> CallingView.tick());
        NeoForge.EVENT_BUS.addListener(StormRenderer::castShadows);
        NeoForge.EVENT_BUS.addListener(StormRenderer::shine);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            Storms.forget();
            EngineMotion.forget();
            ZephyrRenderer.forget();
        });
        LunarLook.register(bus);
    }
}
