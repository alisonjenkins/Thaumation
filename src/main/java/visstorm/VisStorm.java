package visstorm;

import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import visstorm.block.StormBlock;
import visstorm.block.StormBlockEntity;
import visstorm.block.StormItem;
import visstorm.block.StormSync;
import visstorm.storage.Packed;

@Mod(VisStorm.ID)
public final class VisStorm {
    public static final String ID = "visstorm";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);

    public static final DeferredBlock<StormBlock> STORM = BLOCKS.registerBlock("storm", StormBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3, 1200).sound(SoundType.AMETHYST).noOcclusion());
    public static final DeferredItem<BlockItem> STORM_ITEM = ITEMS.registerItem("storm", p -> new StormItem(STORM.get(), p),
            new Item.Properties().stacksTo(1));
    public static final Supplier<BlockEntityType<StormBlockEntity>> STORM_ENTITY = ENTITIES.register("storm",
            () -> BlockEntityType.Builder.of(StormBlockEntity::new, STORM.get()).build(null));
    public static final Supplier<DataComponentType<Packed>> PACKED = COMPONENTS.registerComponentType("packed",
            b -> b.persistent(Packed.CODEC).networkSynchronized(Packed.STREAM_CODEC));

    public VisStorm(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        COMPONENTS.register(bus);
        bus.addListener(StormSync::registerPayloads);
        bus.addListener(StormSync::registerCapabilities);
        bus.addListener(VisStorm::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener(StormSync::chunkSent);
        NeoForge.EVENT_BUS.addListener(StormCommand::register);
        LOG.info("Vis Storm loaded");
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(STORM_ITEM);
        }
    }
}
