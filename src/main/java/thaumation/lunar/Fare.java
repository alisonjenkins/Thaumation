package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.world.entity.Mob;
import thaumation.Config;

/** The vis that a golem sips from the aura around it while it does as a program says. */
final class Fare {
    private Fare() {
    }

    /** Never so much that the aura would miss it. */
    static boolean isThere(Mob body) {
        return Config.GOLEM_DEEDS_PER_VIS.get() == 0 || AuraHelper.getVis(body.level(), body.blockPosition())
                > AuraHelper.getAuraBase(body.level(), body.blockPosition()) * Config.GOLEM_VIS_FLOOR.get();
    }

    static void pay(Mob body) {
        int deeds = Config.GOLEM_DEEDS_PER_VIS.get();
        if (deeds > 0) {
            AuraHelper.drainVis(body.level(), body.blockPosition(), 1F / deeds, false);
        }
    }
}
