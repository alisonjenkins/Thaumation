package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.casters.IInteractWithCaster;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.shared.ModRegistry;
import dan200.computercraft.shared.computer.blocks.AbstractComputerBlockEntity;
import dan200.computercraft.shared.computer.blocks.ComputerBlock;
import dan200.computercraft.shared.computer.blocks.ComputerBlockEntity;
import dan200.computercraft.shared.computer.core.ComputerFamily;
import dan200.computercraft.shared.computer.core.ComputerState;
import dan200.computercraft.shared.computer.core.ServerComputer;
import dan200.computercraft.shared.computer.core.ServerContext;
import dan200.computercraft.shared.computer.inventory.ComputerMenuWithoutInventory;
import dan200.computercraft.shared.network.container.ComputerContainerData;
import dan200.computercraft.shared.platform.RegistryEntry;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredHolder;
import thaumation.golem.LunarHolders;
import thaumation.golem.LunarMemory;

/**
 * The computer in a golem's head, the one in a turtle that becomes a golem, and the one in a Lunar Mind on a desk.
 * ComputerCraft's API has no way to put one in an entity, to tell a turtle's number, or to make a block that is a
 * computer, so this uses the classes behind it, {@code dan200.computercraft.shared}. They may change in any release:
 * nothing else here may use them.
 */
final class GolemComputer {
    /** Set only while a desk's computer is made, which is when ComputerCraft asks for what its programs can use. */
    private static boolean onDesk;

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

    static boolean isOnDesk() {
        return onDesk;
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

    /** Whether the computer or turtle there is near enough, and not locked. */
    static boolean mayUse(Player player, BlockPos pos) {
        return player.level().getBlockEntity(pos) instanceof AbstractComputerBlockEntity computer && computer.isUsable(player);
    }

    static boolean isAdvancedTurtle(Level level, BlockPos pos) {
        return ((TurtleBlockEntity) level.getBlockEntity(pos)).getFamily() != ComputerFamily.NORMAL;
    }

    static LunarMemory memoryOfTurtle(Level level, BlockPos pos) {
        TurtleBlockEntity turtle = (TurtleBlockEntity) level.getBlockEntity(pos);
        return new LunarMemory(turtle.getComputerID(), Optional.ofNullable(turtle.getLabel()), false);
    }

    /** A Lunar Mind that stands by itself: one of ComputerCraft's advanced computers in all but looks. */
    static final class DeskBlock extends ComputerBlock<Desk> implements IInteractWithCaster {
        private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15), Block.box(3, 3, 3, 13, 15, 13));

        DeskBlock(Properties properties, DeferredHolder<BlockEntityType<?>, BlockEntityType<Desk>> type) {
            super(properties.isRedstoneConductor((state, level, pos) -> false), new DeskType(type));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public boolean onCasterRightClick(Level level, ItemStack caster, Player player, BlockPos pos, Direction side, InteractionHand hand) {
            if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof Desk desk) {
                Introducing.desk(server, pos, desk.number());
            }
            return true;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            if (!state.is(next.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof Desk desk) {
                LunarHolders.of(server.getServer()).letGo(desk.getComputerID(), desk.holder());
            }
            super.onRemove(state, level, pos, next, moved);
        }
    }

    static final class Desk extends ComputerBlockEntity {
        Desk(BlockEntityType<Desk> type, BlockPos pos, BlockState state) {
            super(type, pos, state, ComputerFamily.ADVANCED);
        }

        /** A block has no id of its own, but no two stand in one place. */
        private UUID holder() {
            String place = level.dimension().location() + " " + worldPosition.asLong();
            return UUID.nameUUIDFromBytes(place.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        protected ServerComputer createComputer(int id) {
            MinecraftServer server = level.getServer();
            LunarHolders holders = LunarHolders.of(server);
            int number = id;
            if (!holders.take(id, holder())) {
                number = ComputerCraftAPI.createUniqueNumberedSaveDir(server, "computer");
                holders.take(number, holder());
                setComputerID(number);
            }
            onDesk = true;
            try {
                return super.createComputer(number);
            } finally {
                onDesk = false;
            }
        }

        /** Gives it one if it has none yet, or if another has the one on its item. */
        int number() {
            return createServerComputer().getID();
        }

        void turnOn() {
            createServerComputer().turnOn();
        }
    }

    private record DeskType(DeferredHolder<BlockEntityType<?>, BlockEntityType<Desk>> holder) implements RegistryEntry<BlockEntityType<Desk>> {
        @Override
        public ResourceLocation id() {
            return holder.getId();
        }

        @Override
        public BlockEntityType<Desk> get() {
            return holder.get();
        }
    }
}
