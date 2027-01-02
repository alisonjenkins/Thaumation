package thaumationdev;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@Mod("thaumationdev")
public final class ThaumationDev {
    public ThaumationDev(IEventBus bus) {
        // Not by annotation, which would load them in a game without ComputerCraft.
        if (ModList.get().isLoaded("computercraft")) {
            bus.addListener((RegisterGameTestsEvent event) -> {
                event.register(LunarTests.class);
                event.register(TurtleTests.class);
                event.register(MindTests.class);
                event.register(VoiceTests.class);
                event.register(CommandTests.class);
                event.register(DeliveryTests.class);
                event.register(ExampleTests.class);
            });
        }
    }
}
