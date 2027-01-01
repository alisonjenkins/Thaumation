package thaumationdev;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import thaumation.zephyr.Breeze;

/** Puts a Zephyr to work with no screen in the way of looking at it. */
final class Breezes {
    private static final int LOOKS = 200;

    private Breezes() {
    }

    /** Brings one of each of these to the dish, or puts away one of each from nowhere. */
    static void carry(ServerLevel level, BlockPos dish, boolean toChest, String[] items) {
        Breeze breeze = new Breeze(anyone(level), dish);
        breeze.tally();
        for (String name : items) {
            ItemStack one = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(name)));
            ItemStack moved = toChest ? breeze.putAway(one) : breeze.fetch(one, 1, false);
            if (moved.isEmpty() != toChest) {
                throw new IllegalStateException("could not carry " + name);
            }
        }
        breeze.stir();
    }

    /** Fills a chest with as many different items as it holds, starting at a place in the list of all items. */
    static void fill(ServerLevel level, BlockPos pos, int from) {
        Container chest = (Container) level.getBlockEntity(pos);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            Item item = BuiltInRegistries.ITEM.byId(from + i);
            chest.setItem(i, new ItemStack(item == Items.AIR ? Items.DIRT : item));
        }
    }

    static void time(ServerLevel level, BlockPos dish) {
        ServerPlayer player = anyone(level);
        int kinds = 0;
        long start = 0;
        for (int i = -LOOKS; i < LOOKS; i++) {
            if (i == 0) {
                start = System.nanoTime();
            }
            kinds = new Breeze(player, dish).tally().size();
        }
        LogUtils.getLogger().info("SCRIPT one look over {} kinds takes {} ms", kinds, (System.nanoTime() - start) / 1e6 / LOOKS);
    }

    private static ServerPlayer anyone(ServerLevel level) {
        return level.players().getFirst();
    }
}
