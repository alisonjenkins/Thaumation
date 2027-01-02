package thaumation.lunar;

import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.shared.ModRegistry;
import dan200.computercraft.shared.computer.core.ComputerFamily;
import dan200.computercraft.shared.computer.core.ComputerState;
import dan200.computercraft.shared.computer.core.ServerComputer;
import dan200.computercraft.shared.computer.core.ServerContext;
import dan200.computercraft.shared.computer.inventory.ComputerMenuWithoutInventory;
import dan200.computercraft.shared.network.container.ComputerContainerData;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import thaumation.golem.LunarMemory;

/**
 * The computer in a golem's head, and the one in a turtle that becomes a golem. ComputerCraft's API has no way to
 * put one in an entity or to tell a turtle's number, so this uses the classes
 * behind it, {@code dan200.computercraft.shared}. They may change in any release: nothing else here may use them.
 */
final class GolemComputer {
    private final ServerComputer computer;

    GolemComputer(ServerLevel level, BlockPos pos, LunarMemory memory, LunarMind mind) {
        computer = new ServerComputer(level, pos,
                ServerComputer.properties(memory.number(), ComputerFamily.ADVANCED)
                        .label(memory.label().orElse(null)).addComponent(LunarMind.COMPONENT, mind));
        computer.register();
        if (!memory.asleep()) {
            computer.turnOn();
        }
    }

    /** False once ComputerCraft has put it away, which it does when {@link #keepAlive} has not been called for five seconds. */
    boolean isThere() {
        return ServerContext.get(computer.getLevel().getServer()).registry().get(computer.getInstanceUUID()) == computer;
    }

    void keepAlive(ServerLevel level, BlockPos pos) {
        computer.setPosition(level, pos);
        computer.keepAlive();
    }

    Optional<String> label() {
        return Optional.ofNullable(computer.getLabel());
    }

    boolean isOn() {
        return computer.isOn();
    }

    void turnOn() {
        computer.turnOn();
    }

    /** At the prompt of its shell, or wherever else a cursor blinks for somebody to type. */
    boolean waitsForTyping() {
        return computer.getState() == ComputerState.BLINKING;
    }

    void open(ServerPlayer player, Component title, Predicate<Player> mayUse) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                new ComputerMenuWithoutInventory(ModRegistry.Menus.COMPUTER.get(), id, inventory, mayUse, computer), title),
                new ComputerContainerData(computer, ItemStack.EMPTY)::toBytes);
    }

    void close() {
        computer.close();
    }

    /** Null where there is no turtle. */
    static ITurtleAccess turtleAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TurtleBlockEntity turtle ? turtle.getAccess() : null;
    }

    /** Whether it is near enough, and not locked. */
    static boolean mayUseTurtle(Player player, BlockPos pos) {
        return player.level().getBlockEntity(pos) instanceof TurtleBlockEntity turtle && turtle.isUsable(player);
    }

    static boolean isAdvancedTurtle(Level level, BlockPos pos) {
        return ((TurtleBlockEntity) level.getBlockEntity(pos)).getFamily() != ComputerFamily.NORMAL;
    }

    static LunarMemory memoryOfTurtle(Level level, BlockPos pos) {
        TurtleBlockEntity turtle = (TurtleBlockEntity) level.getBlockEntity(pos);
        return new LunarMemory(turtle.getComputerID(), Optional.ofNullable(turtle.getLabel()), false);
    }
}
