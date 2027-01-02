package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.recipe.DustTriggerInput;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Salis Mundus on a computer: it becomes a Lunar Mind, and begins again with what it remembers. */
public record ComputerWaking(Optional<ResearchGate> researchGate) implements Dusting {
    static final RecipeSerializer<ComputerWaking> SERIALIZER = Serializer.of(ComputerWaking::new, ComputerWaking::researchGate);

    /** Not those that can use commands, which only operators may have. */
    private static final Set<ResourceLocation> COMPUTERS = Set.of(
            ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal"),
            ResourceLocation.fromNamespaceAndPath("computercraft", "computer_advanced"));

    @Override
    public boolean matches(DustTriggerInput input, Level level) {
        return COMPUTERS.contains(BuiltInRegistries.BLOCK.getKey(level.getBlockState(input.pos()).getBlock()));
    }

    @Override
    public boolean change(ServerLevel level, BlockPos pos, Player player) {
        DataComponentMap remembered = level.getBlockEntity(pos).collectComponents();
        BlockState mind = DeskMind.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING));
        if (!level.setBlockAndUpdate(pos, mind) || !(level.getBlockEntity(pos) instanceof GolemComputer.Desk desk)) {
            return false;
        }
        desk.applyComponents(remembered, DataComponentPatch.EMPTY);
        desk.turnOn();
        desk.setChanged();
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return new ItemStack(DeskMind.BLOCK);
    }

    @Override
    public RecipeSerializer<ComputerWaking> getSerializer() {
        return SERIALIZER;
    }
}
