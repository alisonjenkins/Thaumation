package thaumation;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.storage.ItemKey;

/** Debug only: {@code /thaumation fill <pos> [kinds]} and {@code /thaumation clear <pos>}. */
public final class StormCommand {
    private static final SimpleCommandExceptionType NO_STORM =
            new SimpleCommandExceptionType(Component.translatable("commands.thaumation.no_storm"));

    private StormCommand() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Thaumation.ID)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("fill").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> fill(c, Integer.MAX_VALUE))
                        .then(Commands.argument("kinds", IntegerArgumentType.integer(1))
                                .executes(c -> fill(c, IntegerArgumentType.getInteger(c, "kinds"))))))
                .then(Commands.literal("clear").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(StormCommand::clear))));
    }

    /** Ignores the limits. One of each of the first {@code kinds} registered items; past the last item, named copies. */
    public static int fill(EddyHeartBlockEntity storm, int kinds) {
        int added = 0;
        int registered = BuiltInRegistries.ITEM.size() - 1;
        int round = 0;
        while (added < kinds && (round == 0 || kinds != Integer.MAX_VALUE)) {
            int before = added;
            for (Item item : BuiltInRegistries.ITEM) {
                if (added >= kinds || item == Items.AIR) {
                    continue;
                }
                ItemStack stack = new ItemStack(item);
                if (round > 0) {
                    stack.set(DataComponents.CUSTOM_NAME, Component.literal("copy " + round));
                }
                storm.contents().vault().restore(ItemKey.of(stack), 1);
                added++;
            }
            if (added == before) {
                break;
            }
            round++;
        }
        storm.setChanged();
        Thaumation.LOG.info("Filled the storm at {} with {} kinds ({} items registered)", storm.getBlockPos(), added, registered);
        return added;
    }

    private static int fill(CommandContext<CommandSourceStack> c, int kinds) throws CommandSyntaxException {
        int added = fill(storm(c), kinds);
        c.getSource().sendSuccess(() -> Component.translatable("commands.thaumation.filled", added), true);
        return added;
    }

    private static int clear(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        storm(c).clearContent();
        c.getSource().sendSuccess(() -> Component.translatable("commands.thaumation.cleared"), true);
        return 1;
    }

    private static EddyHeartBlockEntity storm(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getLoadedBlockPos(c, "pos")) instanceof EddyHeartBlockEntity storm) {
            return storm;
        }
        throw NO_STORM.create();
    }
}
