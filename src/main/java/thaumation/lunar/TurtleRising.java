package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemArm;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemLeg;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.recipe.DustTriggerInput;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.upgrades.UpgradeData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import thaumation.golem.LunarHead;

/** Salis Mundus on a turtle: it stands up as a Lunar Mind golem, with the same computer. */
public record TurtleRising(Optional<ResearchGate> researchGate) implements Dusting {
    private static final ResourceLocation CLAWS = part("golem_combat_adv");
    static final RecipeSerializer<TurtleRising> SERIALIZER = Serializer.of(TurtleRising::new, TurtleRising::researchGate);

    @Override
    public boolean matches(DustTriggerInput input, Level level) {
        return GolemComputer.turtleAt(level, input.pos()) != null;
    }

    /** The golem joins the world first, so that nothing has happened to the turtle yet if the world will not have it. */
    @Override
    public boolean change(ServerLevel level, BlockPos pos, Player player) {
        ITurtleAccess turtle = GolemComputer.turtleAt(level, pos);
        Container inventory = turtle.getInventory();
        List<ItemStack> things = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            things.add(inventory.getItem(i).copy());
        }
        List<ItemStack> tools = new ArrayList<>();
        for (TurtleSide side : TurtleSide.values()) {
            UpgradeData<?> upgrade = turtle.getUpgradeWithData(side);
            if (upgrade != null) {
                tools.add(upgrade.getUpgradeItem().copy());
            }
        }
        String arms = takeArms(tools, player);
        Mob body = make(level, pos, turtle.getDirection(), player.getUUID(), GolemComputer.isAdvancedTurtle(level, pos), arms);
        if (body == null) {
            return false;
        }
        body.setData(LunarHead.MEMORY.get(), GolemComputer.memoryOfTurtle(level, pos));
        things.replaceAll(((IGolemAPI) body).hands()::hold);
        things.addAll(tools);
        if (!level.addFreshEntity(body)) {
            return false;
        }
        inventory.clearContent();
        level.removeBlock(pos, false);
        for (ItemStack thing : things) {
            if (!thing.isEmpty()) {
                ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, thing);
                item.setDefaultPickUpDelay();
                level.addFreshEntity(item);
            }
        }
        return true;
    }

    /** Breakers belong to what the entry asks for. Claws are learned elsewhere, and without that a sword stays a sword. */
    private static String takeArms(List<ItemStack> tools, Player player) {
        for (ItemStack tool : tools) {
            if (tool.is(ItemTags.PICKAXES) || tool.is(ItemTags.AXES) || tool.is(ItemTags.SHOVELS)) {
                tools.remove(tool);
                return "breakers";
            }
        }
        for (ItemStack tool : tools) {
            if (tool.is(ItemTags.SWORDS) && PlayerResearchAccess.of(player).hasCompleted(CLAWS)) {
                tools.remove(tool);
                return "claws";
            }
        }
        return "basic";
    }

    /** Thaumaturge's API cannot give a golem an owner, so that goes in the way a saved golem has it. */
    private static Mob make(ServerLevel level, BlockPos pos, Direction facing, UUID owner, boolean advanced, String arms) {
        if (!(BuiltInRegistries.ENTITY_TYPE.get(part("golem")).create(level) instanceof Mob body) || !(body instanceof IGolemAPI golem)) {
            return null;
        }
        Vec3 at = Vec3.atBottomCenterOf(pos);
        body.moveTo(at.x, at.y, at.z, facing.toYRot(), 0);
        CompoundTag saved = body.saveWithoutId(new CompoundTag());
        saved.putUUID("Owner", owner);
        saved.putByte("v", (byte) 1);
        body.load(saved);
        body.setYBodyRot(facing.toYRot());
        body.setYHeadRot(facing.toYRot());
        golem.applyBuild(golem.properties()
                .withMaterial(part(level, GolemMaterial.REGISTRY_KEY, advanced ? "brass" : "iron"))
                .withHead(LunarHead.HEAD.get())
                .withArms(part(level, GolemArm.REGISTRY_KEY, arms))
                .withLegs(part(level, GolemLeg.REGISTRY_KEY, "walker"))
                .withAddon(part(level, GolemAddon.REGISTRY_KEY, "hauler")));
        EventHooks.finalizeMobSpawn(body, level, level.getCurrentDifficultyAt(pos), MobSpawnType.CONVERSION, null);
        body.setHealth(body.getMaxHealth());
        return body;
    }

    private static <T> T part(Level level, ResourceKey<Registry<T>> kind, String name) {
        return level.registryAccess().registryOrThrow(kind).getOrThrow(ResourceKey.create(kind, part(name)));
    }

    private static ResourceLocation part(String name) {
        return ResourceLocation.fromNamespaceAndPath("thaumaturge", name);
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return new ItemStack(BuiltInRegistries.ITEM.get(part("golem")));
    }

    @Override
    public RecipeSerializer<TurtleRising> getSerializer() {
        return SERIALIZER;
    }
}
