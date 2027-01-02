package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.recipe.DustTrigger;
import com.leclowndu93150.thaumaturge.api.recipe.DustTriggerInput;
import com.leclowndu93150.thaumaturge.api.recipe.DustTriggerPlacement;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import thaumation.Thaumation;

/** Salis Mundus on something of ComputerCraft's, which becomes something else and keeps its computer. */
interface Dusting extends DustTrigger {
    /** Returns false when nothing could be changed, which gives the dust back. */
    boolean change(ServerLevel level, BlockPos pos, Player player);

    static void start(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Thaumation.ID);
        serializers.register("turtle_rising", () -> TurtleRising.SERIALIZER);
        serializers.register("computer_waking", () -> ComputerWaking.SERIALIZER);
        serializers.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (PlayerInteractEvent.RightClickBlock event) -> {
            if (!event.getLevel().isClientSide()) {
                Duster.player = event.getEntity();
                Duster.pos = event.getPos();
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> Duster.player = null);
    }

    /** Thaumaturge does not say who uses the dust before it is too late to refuse. */
    final class Duster {
        private static Player player;
        private static BlockPos pos;

        private Duster() {
        }
    }

    record Serializer<T extends Dusting>(MapCodec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) implements RecipeSerializer<T> {
        static <T extends Dusting> Serializer<T> of(Function<Optional<ResearchGate>, T> make, Function<T, Optional<ResearchGate>> gate) {
            return new Serializer<>(
                    RecordCodecBuilder.mapCodec(i -> i.group(ResearchGate.CODEC.optionalFieldOf("research").forGetter(gate)).apply(i, make)),
                    ByteBufCodecs.optional(ResearchGate.STREAM_CODEC).map(make, gate));
        }
    }

    @Override
    default boolean isMultiblock() {
        return true;
    }

    /** Null, which leaves the dust alone, unless the player may open the computer and break it. */
    @Override
    default DustTriggerPlacement findPlacement(DustTriggerInput input) {
        boolean may = Duster.player instanceof ServerPlayer player && player.level() == input.level() && input.pos().equals(Duster.pos)
                && GolemComputer.mayUse(player, input.pos())
                && !CommonHooks.fireBlockBreak(input.level(), player.gameMode.getGameModeForPlayer(), player, input.pos(),
                        input.clicked()).isCanceled()
                && input.level().getBlockState(input.pos()).equals(input.clicked());
        return may ? DustTriggerPlacement.origin() : null;
    }

    @Override
    default void execute(DustTriggerInput input, Player player, DustTriggerPlacement placement, Direction face) {
        if (!change((ServerLevel) input.level(), input.pos(), player) && !player.getAbilities().instabuild) {
            input.dust().grow(1);
        }
    }

    @Override
    default ItemStack assemble(DustTriggerInput input, HolderLookup.Provider registries) {
        return getResultItem(registries);
    }

    @Override
    default boolean showNotification() {
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    default RecipeType<DustTrigger> getType() {
        return (RecipeType<DustTrigger>) BuiltInRegistries.RECIPE_TYPE.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "dust_trigger"));
    }
}
