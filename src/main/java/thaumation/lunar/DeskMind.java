package thaumation.lunar;

import dan200.computercraft.api.peripheral.PeripheralCapability;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import thaumation.Thaumation;
import thaumation.golem.LunarMemory;

/** The Lunar Mind as a block and an item. Like ComputerCraft's own computers, it is only there with ComputerCraft. */
public final class DeskMind {
    private static final String NAME = "lunar_mind";
    private static final String NUMBER = "computercraft:computer_id";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Thaumation.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Thaumation.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Thaumation.ID);

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GolemComputer.Desk>> ENTITY = ENTITIES.register(NAME, DeskMind::type);
    public static final DeferredBlock<Block> BLOCK = BLOCKS.registerBlock(NAME,
            properties -> new GolemComputer.DeskBlock(properties, ENTITY),
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2).sound(SoundType.WOOD).noOcclusion());
    static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    private DeskMind() {
    }

    static void start(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(PeripheralCapability.get(), ENTITY.get(), (desk, side) -> desk.peripheral()));
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(ITEM);
            }
        });
    }

    private static BlockEntityType<GolemComputer.Desk> type() {
        return BlockEntityType.Builder.of((pos, state) -> new GolemComputer.Desk(ENTITY.get(), pos, state), BLOCK.get()).build(null);
    }

    /** ComputerCraft's API cannot read or write the number on an item, so both go by the way items are saved. */
    static ItemStack item(LunarMemory memory, HolderLookup.Provider registries) {
        CompoundTag components = new CompoundTag();
        components.putInt(NUMBER, memory.number());
        CompoundTag tag = new CompoundTag();
        tag.putString("id", ITEM.getId().toString());
        tag.put("components", components);
        ItemStack mind = ItemStack.parse(registries, tag).orElseThrow();
        memory.label().ifPresent(label -> mind.set(DataComponents.CUSTOM_NAME, Component.literal(label)));
        return mind;
    }

    static LunarMemory memory(ItemStack mind, HolderLookup.Provider registries) {
        CompoundTag components = ((CompoundTag) mind.save(registries)).getCompound("components");
        return new LunarMemory(components.contains(NUMBER) ? components.getInt(NUMBER) : LunarMemory.NONE.number(),
                Optional.ofNullable(mind.get(DataComponents.CUSTOM_NAME)).map(Component::getString), false);
    }
}
