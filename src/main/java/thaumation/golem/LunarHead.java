package thaumation.golem;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemHead;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemPartModel;
import com.leclowndu93150.thaumaturge.api.golems.parts.IGolemPartAbility;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import thaumation.Thaumation;

/**
 * The head of a Lunar Mind golem. It is there with or without ComputerCraft: a golem whose head is unknown
 * would lose its whole build. Only {@code thaumation.lunar} knows what goes on inside it.
 */
public final class LunarHead {
    private static final DeferredRegister<GolemHead> HEADS = DeferredRegister.create(GolemHead.REGISTRY_KEY, Thaumation.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Thaumation.ID);

    private static IGolemPartAbility mind = golem -> { };

    public static final Supplier<GolemHead> HEAD = HEADS.register("lunar", () -> new GolemHead(
            List.of(), id("textures/golem/head_lunar.png"),
            new GolemPartModel(id("models/mesh/golem_head_lunar.ttmesh"), null, GolemPartModel.AttachPoint.HEAD),
            List.of(), golem -> mind.tick(golem), List.of()));
    /** Which of the world's numbered computers a golem thinks with. */
    public static final Supplier<AttachmentType<Integer>> COMPUTER = ATTACHMENTS.register("lunar_computer",
            () -> AttachmentType.<Integer>builder(() -> -1).serialize(Codec.INT).build());

    private LunarHead() {
    }

    public static void register(IEventBus bus) {
        HEADS.register(bus);
        ATTACHMENTS.register(bus);
    }

    public static boolean isWornBy(IGolemAPI golem) {
        return golem.properties().head() == HEAD.get();
    }

    public static void wake(IGolemPartAbility newMind) {
        mind = newMind;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, path);
    }
}
