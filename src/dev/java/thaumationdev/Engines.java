package thaumationdev;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import java.lang.reflect.Field;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import thaumation.Thaumation;
import thaumation.block.EssentiaEngineBlock;
import thaumation.engine.EngineMenu;
import thaumation.engine.EssentiaEngineBlockEntity;

/** Sets up Engines for scripts. */
final class Engines {
    private Engines() {
    }

    /** Places an Engine if there is none, and fills it with an essentia, or empties it for "none". */
    static void fill(ServerLevel level, BlockPos pos, String aspect) throws ReflectiveOperationException {
        EssentiaEngineBlockEntity engine = at(level, pos);
        Field held = EssentiaEngineBlockEntity.class.getDeclaredField("held");
        held.setAccessible(true);
        held.set(engine, null);
        if (!aspect.equals("none")) {
            var holder = Aspects.resolve(level, ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(aspect)));
            EssentiaAccess.conduit(level, pos, Direction.DOWN).insert(holder, 1000, Direction.DOWN, false);
        }
        level.sendBlockUpdated(pos, engine.getBlockState(), engine.getBlockState(), 2);
    }

    /** Shows it a recipe, nine items with "-" for an empty place, and hands it a stack of each. */
    static void show(ServerLevel level, BlockPos pos, int keep, String[] items) {
        EssentiaEngineBlockEntity engine = at(level, pos);
        ServerPlayer player = level.players().getFirst();
        EngineMenu menu = new EngineMenu(0, player.getInventory(), pos);
        for (int i = 0; i < 9; i++) {
            menu.setCarried(stack(items[i]));
            menu.clickMenuButton(player, i);
        }
        menu.setCarried(ItemStack.EMPTY);
        while (engine.kept() < keep) {
            menu.clickMenuButton(player, EngineMenu.FIRST_STEP + 2);
        }
        Arrays.stream(items).distinct().map(Engines::stack).filter(stack -> !stack.isEmpty())
                .forEach(stack -> engine.handler().insertItem(0, stack.copyWithCount(stack.getMaxStackSize()), false));
    }

    private static ItemStack stack(String id) {
        return id.equals("-") ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static EssentiaEngineBlockEntity at(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof EssentiaEngineBlockEntity)) {
            EssentiaEngineBlock block = Thaumation.ESSENTIA_ENGINE.get();
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            block.setPlacedBy(level, pos, level.getBlockState(pos), level.players().getFirst(), new ItemStack(block));
        }
        return (EssentiaEngineBlockEntity) level.getBlockEntity(pos);
    }
}
