package thaumation;

import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.recipe.RegisterWorkbenchAuraSourcesEvent;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.IBlockCapabilityProvider;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import thaumation.calling.Calling;
import thaumation.block.BrassMooringBlock;
import thaumation.block.BrassMooringBlockEntity;
import thaumation.block.Drunk;
import thaumation.block.EddyHeartBlock;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.EddyHeartItem;
import thaumation.block.EssentiaEngineBlock;
import thaumation.block.OvenBlock;
import thaumation.block.OvenPartBlock;
import thaumation.block.RunedMooringBlock;
import thaumation.block.Seed;
import thaumation.block.StormSync;
import thaumation.block.TetheredBlock;
import thaumation.engine.EngineHandler;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineSocket;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.golem.LunarHead;
import thaumation.lunar.ComputerCraftVersion;
import thaumation.lunar.Lunar;
import thaumation.menu.EddyMenu;
import thaumation.menu.ZephyrMenu;
import thaumation.recipe.UnmakingRecipe;
import thaumation.storage.Packed;
import thaumation.storage.StormState;
import thaumation.stream.MotusMouth;
import thaumation.oven.OvenBlockEntity;
import thaumation.oven.OvenItem;
import thaumation.stream.Sigil;
import thaumation.stream.SigilItem;
import thaumation.stream.SpoutBlock;
import thaumation.stream.SpoutBlockEntity;
import thaumation.stream.SpoutMenu;
import thaumation.stream.StreamRingBlock;
import thaumation.stream.StreamRingBlockEntity;
import thaumation.stream.Wand;
import thaumation.zephyr.ZephyrBlock;
import thaumation.zephyr.ZephyrBlockEntity;

@Mod(Thaumation.ID)
public final class Thaumation {
    public static final String ID = "thaumation";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    /** As bedrock. */
    private static final float BLAST_PROOF = 3_600_000;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);

    public static final Supplier<RecipeType<UnmakingRecipe>> CRUSHING = RECIPE_TYPES.register("crushing", id -> RecipeType.simple(id));
    public static final Supplier<RecipeSerializer<UnmakingRecipe>> CRUSHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("crushing", () -> new UnmakingRecipe.Serializer(UnmakingRecipe::crushing));
    public static final Supplier<RecipeType<UnmakingRecipe>> WASHING = RECIPE_TYPES.register("washing", id -> RecipeType.simple(id));
    public static final Supplier<RecipeSerializer<UnmakingRecipe>> WASHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("washing", () -> new UnmakingRecipe.Serializer(UnmakingRecipe::washing));
    public static final DeferredBlock<EddyHeartBlock> EDDY_HEART = BLOCKS.registerBlock("eddy_heart", EddyHeartBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3, BLAST_PROOF).pushReaction(PushReaction.BLOCK).sound(SoundType.AMETHYST).noOcclusion());
    public static final DeferredItem<BlockItem> EDDY_HEART_ITEM = ITEMS.registerItem("eddy_heart", p -> new EddyHeartItem(EDDY_HEART.get(), p),
            new Item.Properties().stacksTo(1));
    public static final DeferredBlock<BrassMooringBlock> BRASS_MOORING = BLOCKS.registerBlock("brass_mooring", BrassMooringBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3, BLAST_PROOF).pushReaction(PushReaction.BLOCK).sound(SoundType.COPPER).noOcclusion()
                    .lightLevel(state -> 2 * state.getValue(BrassMooringBlock.LEVEL)));
    public static final DeferredItem<BlockItem> BRASS_MOORING_ITEM = ITEMS.registerSimpleBlockItem(BRASS_MOORING);
    public static final DeferredBlock<RunedMooringBlock> RUNED_MOORING = BLOCKS.registerBlock("runed_mooring", RunedMooringBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3, BLAST_PROOF).pushReaction(PushReaction.BLOCK).sound(SoundType.COPPER).noOcclusion()
                    .lightLevel(state -> 2 * state.getValue(BrassMooringBlock.LEVEL)));
    public static final DeferredItem<BlockItem> RUNED_MOORING_ITEM = ITEMS.registerSimpleBlockItem(RUNED_MOORING);
    public static final DeferredBlock<EssentiaEngineBlock> ESSENTIA_ENGINE = BLOCKS.registerBlock("essentia_engine", EssentiaEngineBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3, BLAST_PROOF).pushReaction(PushReaction.BLOCK).sound(SoundType.COPPER).noOcclusion().randomTicks());
    public static final DeferredItem<BlockItem> ESSENTIA_ENGINE_ITEM = ITEMS.registerSimpleBlockItem(ESSENTIA_ENGINE);
    public static final DeferredBlock<OvenBlock> OVEN = BLOCKS.registerBlock("oven", OvenBlock::new,
            ovenBricks().lightLevel(state -> state.getValue(OvenBlock.LIT) ? 9 : 0));
    public static final DeferredItem<BlockItem> OVEN_ITEM = ITEMS.registerItem("oven", p -> new OvenItem(OVEN.get(), p));
    public static final DeferredBlock<OvenPartBlock> OVEN_PART = BLOCKS.registerBlock("oven_part", OvenPartBlock::new, ovenBricks().randomTicks());
    public static final DeferredBlock<ZephyrBlock> ZEPHYR = BLOCKS.registerBlock("zephyr", ZephyrBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5f, 6).pushReaction(PushReaction.DESTROY).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredItem<BlockItem> ZEPHYR_ITEM = ITEMS.registerSimpleBlockItem(ZEPHYR);
    public static final DeferredBlock<StreamRingBlock> STREAM_RING = BLOCKS.registerBlock("stream_ring", StreamRingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5f, 6).pushReaction(PushReaction.DESTROY).sound(SoundType.COPPER).noOcclusion().noCollission());
    public static final DeferredItem<BlockItem> STREAM_RING_ITEM = ITEMS.registerSimpleBlockItem(STREAM_RING);
    public static final DeferredBlock<SpoutBlock> SPOUT = BLOCKS.registerBlock("spout", SpoutBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5f, 6).pushReaction(PushReaction.DESTROY).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredItem<BlockItem> SPOUT_ITEM = ITEMS.registerSimpleBlockItem(SPOUT);
    public static final DeferredItem<SigilItem> SIGIL_DRAW = sigil("sigil_draw", Sigil.DRAW);
    public static final DeferredItem<SigilItem> SIGIL_KEEP = sigil("sigil_keep", Sigil.KEEP);
    public static final DeferredItem<SigilItem> SIGIL_WELCOME = sigil("sigil_welcome", Sigil.WELCOME);
    public static final DeferredItem<SigilItem> SIGIL_OFFER = sigil("sigil_offer", Sigil.OFFER);
    public static final DeferredItem<SigilItem> SIGIL_MAKE = sigil("sigil_make", Sigil.MAKE);
    public static final Supplier<BlockEntityType<EddyHeartBlockEntity>> EDDY_HEART_ENTITY = ENTITIES.register("eddy_heart",
            () -> BlockEntityType.Builder.of(EddyHeartBlockEntity::new, EDDY_HEART.get()).build(null));
    public static final Supplier<BlockEntityType<BrassMooringBlockEntity>> BRASS_MOORING_ENTITY = ENTITIES.register("brass_mooring",
            () -> BlockEntityType.Builder.of(BrassMooringBlockEntity::new, BRASS_MOORING.get(), RUNED_MOORING.get()).build(null));
    public static final Supplier<BlockEntityType<EssentiaEngineBlockEntity>> ESSENTIA_ENGINE_ENTITY = ENTITIES.register("essentia_engine",
            () -> BlockEntityType.Builder.of(EssentiaEngineBlockEntity::new, ESSENTIA_ENGINE.get()).build(null));
    public static final Supplier<BlockEntityType<OvenBlockEntity>> OVEN_ENTITY = ENTITIES.register("oven",
            () -> BlockEntityType.Builder.of(OvenBlockEntity::new, OVEN.get()).build(null));
    public static final Supplier<BlockEntityType<ZephyrBlockEntity>> ZEPHYR_ENTITY = ENTITIES.register("zephyr",
            () -> BlockEntityType.Builder.of(ZephyrBlockEntity::new, ZEPHYR.get()).build(null));
    public static final Supplier<BlockEntityType<StreamRingBlockEntity>> STREAM_RING_ENTITY = ENTITIES.register("stream_ring",
            () -> BlockEntityType.Builder.of(StreamRingBlockEntity::new, STREAM_RING.get()).build(null));
    public static final Supplier<BlockEntityType<SpoutBlockEntity>> SPOUT_ENTITY = ENTITIES.register("spout",
            () -> BlockEntityType.Builder.of(SpoutBlockEntity::new, SPOUT.get()).build(null));
    public static final Supplier<MenuType<EddyMenu>> EDDY_MENU = MENUS.register("eddy_heart",
            () -> IMenuTypeExtension.create((id, inventory, data) -> new EddyMenu(id, inventory, data.readBlockPos())));
    public static final Supplier<MenuType<EngineMenu>> ENGINE_MENU = MENUS.register("essentia_engine",
            () -> IMenuTypeExtension.create((id, inventory, data) -> new EngineMenu(id, inventory, data.readBlockPos())));
    public static final Supplier<MenuType<SpoutMenu>> SPOUT_MENU = MENUS.register("spout",
            () -> IMenuTypeExtension.create((id, inventory, data) -> new SpoutMenu(id, inventory, data.readBlockPos())));
    public static final Supplier<MenuType<ZephyrMenu>> ZEPHYR_MENU = MENUS.register("zephyr",
            () -> IMenuTypeExtension.create((id, inventory, data) -> new ZephyrMenu(id, inventory, data.readBlockPos())));
    public static final Supplier<DataComponentType<Drunk>> DRUNK = COMPONENTS.registerComponentType("drunk",
            b -> b.persistent(Drunk.CODEC).networkSynchronized(Drunk.STREAM_CODEC));
    public static final Supplier<DataComponentType<Packed>> PACKED = COMPONENTS.registerComponentType("packed",
            b -> b.persistent(Packed.CODEC).networkSynchronized(Packed.STREAM_CODEC));
    public static final Supplier<DataComponentType<StormState>> STORM = COMPONENTS.registerComponentType("storm",
            b -> b.persistent(StormState.CODEC).networkSynchronized(StormState.STREAM_CODEC));

    public Thaumation(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        COMPONENTS.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        bus.addListener(StormSync::registerPayloads);
        bus.addListener(Thaumation::registerCapabilities);
        bus.addListener(Thaumation::fillCreativeTabs);
        bus.addListener((RegisterWorkbenchAuraSourcesEvent event) -> event.register(EssentiaEngineBlockEntity::supplyVis));
        NeoForge.EVENT_BUS.addListener(StormSync::chunkSent);
        NeoForge.EVENT_BUS.addListener(StormCommand::register);
        NeoForge.EVENT_BUS.addListener(TetheredBlock::breaking);
        NeoForge.EVENT_BUS.addListener(Wand::loggedOut);
        NeoForge.EVENT_BUS.addListener(Seed::crouching);
        NeoForge.EVENT_BUS.addListener(Calling::pointed);
        LOG.info("Thaumation loaded");
        LunarHead.register(bus);
        String computers = ComputerCraftVersion.loaded();
        if (computers != null && ComputerCraftVersion.fits(computers)) {
            Lunar.start(bus);
        } else if (computers != null) {
            LOG.warn("Lunar Mind golems do not know ComputerCraft {}. They will be ordinary golems", computers);
        }
    }

    private static BlockBehaviour.Properties ovenBricks() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2, 6).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).sound(SoundType.DECORATED_POT).noOcclusion();
    }

    private static DeferredItem<SigilItem> sigil(String name, Sigil sigil) {
        return ITEMS.registerItem(name, p -> new SigilItem(sigil, p), new Item.Properties());
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        EssentiaCapabilities.registerConduit(event, BRASS_MOORING_ENTITY.get(), (mooring, side) -> mooring);
        EssentiaCapabilities.registerConduit(event, EDDY_HEART_ENTITY.get(), (heart, side) -> MotusMouth.of(heart.streams()));
        EssentiaCapabilities.registerConduit(event, STREAM_RING_ENTITY.get(), (ring, side) -> MotusMouth.of(ring.streams()));
        event.registerBlockEntity(EssentiaCapabilities.ASPECT_QUERY, BRASS_MOORING_ENTITY.get(), (mooring, side) -> mooring);
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> EngineHandler.at(level, pos, state), ESSENTIA_ENGINE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, OvenBlockEntity::chimneyAt, OVEN_PART.get());
        IBlockCapabilityProvider<EngineSocket, Direction> socket = (level, pos, state, entity, side) -> EngineSocket.at(level, pos, state);
        EssentiaCapabilities.registerConduitBlock(event, socket::getCapability, ESSENTIA_ENGINE.get());
        event.registerBlock(EssentiaCapabilities.ASPECT_QUERY, socket::getCapability, ESSENTIA_ENGINE.get());
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(EDDY_HEART_ITEM);
            event.accept(BRASS_MOORING_ITEM);
            event.accept(RUNED_MOORING_ITEM);
            event.accept(ESSENTIA_ENGINE_ITEM);
            event.accept(OVEN_ITEM);
            event.accept(ZEPHYR_ITEM);
            event.accept(STREAM_RING_ITEM);
            event.accept(SPOUT_ITEM);
            event.accept(SIGIL_DRAW);
            event.accept(SIGIL_KEEP);
            event.accept(SIGIL_WELCOME);
            event.accept(SIGIL_OFFER);
            event.accept(SIGIL_MAKE);
        }
    }
}
