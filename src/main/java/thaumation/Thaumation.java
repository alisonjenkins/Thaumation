package thaumation;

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
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import thaumation.block.BrassMooringBlock;
import thaumation.block.EddyHeartBlock;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.EddyHeartItem;
import thaumation.block.StormSync;
import thaumation.storage.Packed;

@Mod(Thaumation.ID)
public final class Thaumation {
    public static final String ID = "thaumation";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);

    public static final DeferredBlock<EddyHeartBlock> EDDY_HEART = BLOCKS.registerBlock("eddy_heart", EddyHeartBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3, 1200).sound(SoundType.AMETHYST).noOcclusion());
    public static final DeferredItem<BlockItem> EDDY_HEART_ITEM = ITEMS.registerItem("eddy_heart", p -> new EddyHeartItem(EDDY_HEART.get(), p),
            new Item.Properties().stacksTo(1));
    public static final DeferredBlock<BrassMooringBlock> BRASS_MOORING = BLOCKS.registerBlock("brass_mooring", BrassMooringBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3, 1200).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredItem<BlockItem> BRASS_MOORING_ITEM = ITEMS.registerSimpleBlockItem(BRASS_MOORING);
    public static final Supplier<BlockEntityType<EddyHeartBlockEntity>> EDDY_HEART_ENTITY = ENTITIES.register("eddy_heart",
            () -> BlockEntityType.Builder.of(EddyHeartBlockEntity::new, EDDY_HEART.get()).build(null));
    public static final Supplier<DataComponentType<Packed>> PACKED = COMPONENTS.registerComponentType("packed",
            b -> b.persistent(Packed.CODEC).networkSynchronized(Packed.STREAM_CODEC));

    public Thaumation(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        COMPONENTS.register(bus);
        bus.addListener(StormSync::registerPayloads);
        bus.addListener(Thaumation::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener(StormSync::chunkSent);
        NeoForge.EVENT_BUS.addListener(StormCommand::register);
        LOG.info("Thaumation loaded");
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(EDDY_HEART_ITEM);
            event.accept(BRASS_MOORING_ITEM);
        }
    }
}
