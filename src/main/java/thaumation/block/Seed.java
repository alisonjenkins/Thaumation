package thaumation.block;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import thaumation.Lore;
import thaumation.storage.StormState.Phase;
import thaumation.storage.StormState.Rank;
import thaumation.storage.StormState;

/** The Void Seed that an Eddy folds up around to become a Gyre, and that it gives back if it is let go. */
public final class Seed {
    private static final ResourceKey<Item> ITEM =
            ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("thaumaturge", "void_seed"));

    private Seed() {
    }

    /** True if the storm took a seed. To a player who does not know what it does, it is a thing like any other. */
    static boolean plant(Player player, ItemStack held, EddyHeartBlockEntity storm) {
        if (!held.getItemHolder().is(ITEM) || !storm.state().equals(StormState.DEFAULT) || !Lore.THE_CALLING.knownTo(player) || !Lore.GYRE.knownTo(player)) {
            return false;
        }
        held.shrink(1);
        storm.become(new StormState(Rank.GYRE, Phase.ASLEEP));
        return true;
    }

    /** True if the storm gave its seed back, and is an Eddy again. */
    static boolean giveBack(Player player, EddyHeartBlockEntity storm) {
        if (!storm.state().gyre() || storm.awake() || storm.calling() != null) {
            return false;
        }
        storm.become(StormState.DEFAULT);
        player.getInventory().placeItemBackInInventory(new ItemStack(BuiltInRegistries.ITEM.getOrThrow(ITEM)));
        return true;
    }

    /** A crouching player with something in the other hand would not touch the block at all. */
    public static void crouching(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isSecondaryUseActive() && event.getEntity().getMainHandItem().isEmpty()
                && event.getLevel().getBlockEntity(event.getPos()) instanceof EddyHeartBlockEntity storm
                && storm.state().gyre() && !storm.awake() && event.getUseBlock() == TriState.DEFAULT) {
            event.setUseBlock(TriState.TRUE);
        }
    }
}
