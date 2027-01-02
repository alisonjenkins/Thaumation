package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import thaumation.Thaumation;

/** What an Engine does with the essentia in it. All but Fabrico turn one item at a time into another. */
public enum EngineWork {
    FABRICO(TTAspects.FABRICO),
    PERDITIO(TTAspects.PERDITIO),
    AQUA(TTAspects.AQUA),
    INSTRUMENTUM(TTAspects.INSTRUMENTUM),
    NONE(null);

    @Nullable
    private final ResourceKey<IAspect> aspect;

    EngineWork(@Nullable ResourceKey<IAspect> aspect) {
        this.aspect = aspect;
    }

    public Holder<IAspect> aspect(HolderLookup.Provider registries) {
        return registries.holderOrThrow(aspect);
    }

    /** An Engine that never held any essentia shows itself as a maker of things. */
    static EngineWork of(@Nullable Holder<IAspect> held) {
        if (held == null) {
            return FABRICO;
        }
        for (EngineWork work : values()) {
            if (work.aspect != null && held.is(work.aspect)) {
                return work;
            }
        }
        return NONE;
    }

    /** The recipes that it goes by, in the order in which the game tries them, if they are of our own kinds. */
    List<? extends RecipeHolder<? extends Recipe<SingleRecipeInput>>> recipes(Level level) {
        return switch (this) {
            case PERDITIO -> level.getRecipeManager().getAllRecipesFor(Thaumation.CRUSHING.get());
            case AQUA -> level.getRecipeManager().getAllRecipesFor(Thaumation.WASHING.get());
            default -> List.of();
        };
    }

    /** Whether it turns one item into another, without a pattern. */
    public boolean single() {
        return this == PERDITIO || this == AQUA || this == INSTRUMENTUM;
    }

    /** What this work makes of the item. A stonecutter has many answers, so Instrumentum needs to be told which. */
    @Nullable
    RecipeHolder<? extends Recipe<SingleRecipeInput>> recipe(Level level, ItemStack stack, @Nullable ResourceLocation cut) {
        if (stack.isEmpty()) {
            return null;
        }
        SingleRecipeInput input = new SingleRecipeInput(stack);
        RecipeHolder<? extends Recipe<SingleRecipeInput>> found = switch (this) {
            case PERDITIO -> level.getRecipeManager().getRecipeFor(Thaumation.CRUSHING.get(), input, level).orElse(null);
            case AQUA -> level.getRecipeManager().getRecipeFor(Thaumation.WASHING.get(), input, level).orElse(null);
            case INSTRUMENTUM -> {
                var chosen = cut(level, cut);
                yield chosen != null && chosen.value().matches(input, level) ? chosen : null;
            }
            default -> null;
        };
        return found == null || found.value().assemble(input, level.registryAccess()).isEmpty() ? null : found;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    static RecipeHolder<? extends Recipe<SingleRecipeInput>> cut(Level level, @Nullable ResourceLocation id) {
        RecipeHolder<?> found = id == null ? null : level.getRecipeManager().byKey(id).orElse(null);
        return found != null && found.value().getType() == RecipeType.STONECUTTING ? (RecipeHolder<? extends Recipe<SingleRecipeInput>>) found : null;
    }
}
