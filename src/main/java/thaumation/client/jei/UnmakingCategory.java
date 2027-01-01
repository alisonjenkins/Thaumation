package thaumation.client.jei;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.engine.EngineWork;
import thaumation.recipe.UnmakingRecipe;

/** What an Engine makes of one thing while it is fed one essentia. */
final class UnmakingCategory extends AbstractRecipeCategory<RecipeHolder<UnmakingRecipe>> {
    static final RecipeType<RecipeHolder<UnmakingRecipe>> CRUSHING = RecipeType.createFromVanilla(Thaumation.CRUSHING.get());
    static final RecipeType<RecipeHolder<UnmakingRecipe>> WASHING = RecipeType.createFromVanilla(Thaumation.WASHING.get());
    private static final int WIDTH = 104;
    private static final int HEIGHT = 26;
    private static final int TOP = 5;
    private static final int CELL = 16;
    private static final int ASPECT_X = 2;
    private static final int IN_X = 26;
    private static final int ARROW_X = 48;
    private static final int OUT_X = 82;

    private final EngineWork work;

    UnmakingCategory(IGuiHelper gui, RecipeType<RecipeHolder<UnmakingRecipe>> type, EngineWork work) {
        super(type, Component.translatable(type.getUid().toLanguageKey("jei")), gui.createDrawableItemLike(Thaumation.ESSENTIA_ENGINE.get()), WIDTH, HEIGHT);
        this.work = work;
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<UnmakingRecipe> recipe) {
        return recipe.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<UnmakingRecipe> recipe, IFocusGroup focuses) {
        layout.addInputSlot(IN_X, TOP).setStandardSlotBackground().addIngredients(recipe.value().getIngredients().getFirst());
        layout.addOutputSlot(OUT_X, TOP).setOutputSlotBackground()
                .addItemStack(recipe.value().getResultItem(Minecraft.getInstance().level.registryAccess()));
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<UnmakingRecipe> recipe, IFocusGroup focuses) {
        extras.addAnimatedRecipeArrow(Config.ENGINE_TICKS.get()).setPosition(ARROW_X, TOP);
    }

    @Override
    public void draw(RecipeHolder<UnmakingRecipe> recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
        AspectRendering.renderGui(graphics, Minecraft.getInstance().font, ASPECT_X, TOP, aspect(), Config.ENGINE_COST.get());
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, RecipeHolder<UnmakingRecipe> recipe, IRecipeSlotsView slots, double x, double y) {
        if (x >= ASPECT_X && x < ASPECT_X + CELL && y >= TOP && y < TOP + CELL) {
            tooltip.add(AspectComponents.name(aspect()));
        }
    }

    private Holder<IAspect> aspect() {
        return work.aspect(Minecraft.getInstance().level.registryAccess());
    }
}
