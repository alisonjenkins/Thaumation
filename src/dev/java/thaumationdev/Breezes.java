package thaumationdev;

import com.mojang.logging.LogUtils;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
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

    static void stock(ServerLevel level, BlockPos pos, String item, int count) {
        IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        ItemStack left = ItemHandlerHelper.insertItem(chest, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)), count), false);
        if (!left.isEmpty()) {
            throw new IllegalStateException(left + " does not fit at " + pos);
        }
    }

    private static final Map<BlockPos, String> REMEMBERED = new HashMap<>();

    static void remember(ServerLevel level, BlockPos pos) {
        REMEMBERED.put(pos, describe(level, pos));
    }

    static boolean same(Level level, BlockPos pos) {
        return describe(level, pos).equals(REMEMBERED.get(pos));
    }

    private static String describe(Level level, BlockPos pos) {
        return level.getBlockState(pos) + " " + level.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess());
    }

    static void claim(ServerLevel level, String x, String z) throws ReflectiveOperationException {
        Object teams = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api").invoke(null);
        Object manager = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API").getMethod("getManager").invoke(teams);
        Class<?> type = Class.forName("dev.ftb.mods.ftbteams.api.Team");
        for (Object team : (Collection<?>) Class.forName("dev.ftb.mods.ftbteams.api.TeamManager").getMethod("getTeams").invoke(manager)) {
            if ((boolean) type.getMethod("isServerTeam").invoke(team)) {
                level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),
                        "ftbchunks admin claim_as " + type.getMethod("getShortName").invoke(team) + " 0 " + x + " " + z);
                return;
            }
        }
        throw new IllegalStateException("no team of strangers");
    }

    private static ServerPlayer anyone(ServerLevel level) {
        return level.players().getFirst();
    }
}
