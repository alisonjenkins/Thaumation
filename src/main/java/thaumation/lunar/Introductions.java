package thaumation.lunar;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Who introduced each mind to which storm. Kept by the number of the mind, which goes with it from desk to golem and
 * back. A copy of a mind gets a number of its own, and so has to be introduced anew.
 */
public final class Introductions extends SavedData {
    private static final String FILE = "thaumation_lunar_introductions";
    private static final Codec<Map<String, Introduction>> CODEC = Codec.unboundedMap(Codec.STRING, Introduction.CODEC);

    private final Map<String, Introduction> all = new HashMap<>();

    public static Introductions of(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new Factory<>(Introductions::new, Introductions::load, null), FILE);
    }

    private static Introductions load(CompoundTag tag, HolderLookup.Provider registries) {
        Introductions introductions = new Introductions();
        CODEC.parse(NbtOps.INSTANCE, tag.get("introductions")).resultOrPartial().ifPresent(introductions.all::putAll);
        return introductions;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("introductions", CODEC.encodeStart(NbtOps.INSTANCE, all).getOrThrow());
        return tag;
    }

    void put(int number, Introduction introduction) {
        if (!introduction.equals(all.put(Integer.toString(number), introduction))) {
            setDirty();
        }
    }

    /** With what whoever introduced them knows now, if they are here to be asked. */
    @Nullable
    public Introduction get(MinecraftServer server, int number) {
        Introduction found = all.get(Integer.toString(number));
        ServerPlayer by = found == null ? null : server.getPlayerList().getPlayer(found.by());
        if (by != null) {
            List<String> known = Introduction.loreOf(by);
            if (!known.equals(found.known())) {
                found = found.knowing(known);
                put(number, found);
            }
        }
        return found;
    }
}
