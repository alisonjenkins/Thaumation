package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.LuaFunction;

/** {@code thaumation.aura}: the aura where the mind is. Any mind can hear it, without an introduction. */
public final class AuraApi extends Voice {
    private static final String[] MOONS = {"full", "waning gibbous", "third quarter", "waning crescent", "new",
            "waxing crescent", "first quarter", "waxing gibbous"};

    AuraApi(IComputerSystem computer) {
        super(computer, "aura");
    }

    @LuaFunction(mainThread = true)
    public final double vis() {
        return AuraHelper.getVis(speaker.level(), speaker.place());
    }

    @LuaFunction(mainThread = true)
    public final double flux() {
        return AuraHelper.getFlux(speaker.level(), speaker.place());
    }

    /** The share of the aura that is flux, from 0 to 1, by which a Governor rests its Engine. */
    @LuaFunction(mainThread = true)
    public final double pollution() {
        return Math.clamp(AuraHelper.getFluxSaturation(speaker.level(), speaker.place()), 0, 1);
    }

    @LuaFunction(mainThread = true)
    public final String moon() {
        return MOONS[speaker.level().getMoonPhase()];
    }
}
