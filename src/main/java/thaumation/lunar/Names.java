package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import dan200.computercraft.api.lua.LuaException;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import thaumation.storage.ItemKey;

/** What programs call things. */
final class Names {
    private static final String THAUMATURGE = "thaumaturge";

    private Names() {
    }

    static Item item(String name) throws LuaException {
        ResourceLocation id = ResourceLocation.tryParse(name);
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) {
            throw new LuaException("There is no item called " + name);
        }
        return item;
    }

    static String of(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    static String of(ItemKey key) {
        return of(key.item());
    }

    /** One of Thaumaturge's by its name alone. */
    static Holder<IAspect> aspect(ServerLevel level, String name) throws LuaException {
        ResourceLocation id = name.indexOf(':') < 0 ? ResourceLocation.tryBuild(THAUMATURGE, name) : ResourceLocation.tryParse(name);
        Holder<IAspect> found = id == null ? null
                : level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).get(ResourceKey.create(IAspect.REGISTRY_KEY, id)).orElse(null);
        if (found == null) {
            throw new LuaException("There is no aspect called " + name);
        }
        return found;
    }

    static String of(Holder<IAspect> aspect) {
        ResourceLocation id = aspect.unwrapKey().orElseThrow().location();
        return id.getNamespace().equals(THAUMATURGE) ? id.getPath() : id.toString();
    }

    static int amount(int amount, int most) throws LuaException {
        if (amount < 1 || amount > most) {
            throw new LuaException("Amount " + amount + " out of range, from 1 to " + most);
        }
        return amount;
    }
}
