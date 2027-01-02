package thaumation;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** What a player has read in the Thaumonomicon. */
public enum Lore {
    THE_CALLING("the_calling"),
    GYRE("gyre"),
    STREAMS("streams"),
    SPOUTS("spouts"),
    GREATER_SIGILS("greater_sigils");

    /** The page that says how it is done. The one before only wonders about it. */
    private static final int TOLD = 1;

    public final ResourceLocation entry;

    Lore(String path) {
        entry = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, path);
    }

    public boolean knownTo(Player player) {
        PlayerResearch research = PlayerResearchAccess.of(player);
        return research.hasCompleted(entry) || research.knows(entry) && research.hasReachedStage(entry, TOLD);
    }
}
