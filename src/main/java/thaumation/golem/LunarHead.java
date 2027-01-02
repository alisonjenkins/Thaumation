package thaumation.golem;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemHead;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemPartModel;
import com.leclowndu93150.thaumaturge.api.golems.parts.IGolemPartAbility;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import thaumation.Thaumation;
import thaumation.lunar.MindsAwake;

/**
 * The head of a Lunar Mind golem. It is there with or without ComputerCraft: a golem whose head is unknown
 * would lose its whole build. Only {@code thaumation.lunar} knows what goes on inside it.
 */
public final class LunarHead {
    private static final DeferredRegister<GolemHead> HEADS = DeferredRegister.create(GolemHead.REGISTRY_KEY, Thaumation.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Thaumation.ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Thaumation.ID);

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, Thaumation.ID);

    /** No research has this name. Without it a Golem Press would offer the head to everybody, and for nothing. */
    private static final ResourceLocation NOT_PRESSED = id("not_made_in_a_press");

    private static IGolemPartAbility mind = golem -> { };

    public static final Supplier<GolemHead> HEAD = HEADS.register("lunar", () -> new GolemHead(
            List.of(NOT_PRESSED), id("textures/golem/head_lunar.png"),
            new GolemPartModel(id("models/mesh/golem_head_lunar.ttmesh"), null, GolemPartModel.AttachPoint.HEAD),
            List.of(), golem -> mind.tick(golem), List.of()));
    public static final Supplier<AttachmentType<LunarMemory>> MEMORY = ATTACHMENTS.register("lunar_memory",
            () -> AttachmentType.builder(() -> LunarMemory.NONE).serialize(LunarMemory.CODEC).build());
    /** For those who see the golem. It is not saved: a mind sets it again as soon as it wakes. */
    public static final Supplier<AttachmentType<Pace>> PACE = ATTACHMENTS.register("lunar_pace",
            () -> AttachmentType.builder(() -> Pace.SLOW).sync(Pace.STREAM_CODEC).build());
    /** The memory on the item of a golem that was picked up. */
    public static final Supplier<DataComponentType<LunarMemory>> CARRIED = COMPONENTS.registerComponentType("lunar_memory",
            b -> b.persistent(LunarMemory.CODEC).networkSynchronized(LunarMemory.STREAM_CODEC));

    private LunarHead() {
    }

    public static void register(IEventBus bus) {
        HEADS.register(bus);
        ATTACHMENTS.register(bus);
        COMPONENTS.register(bus);
        CONDITIONS.register("minds_awake", () -> MindsAwake.CODEC);
        CONDITIONS.register(bus);
        LunarCarrying.register();
    }

    public static boolean isWornBy(IGolemAPI golem) {
        return golem.properties().head() == HEAD.get();
    }

    public static LunarMemory memory(Entity golem) {
        return golem.getExistingData(MEMORY.get()).orElse(LunarMemory.NONE);
    }

    public static void wake(IGolemPartAbility newMind) {
        mind = newMind;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, path);
    }
}
