package thaumation.golem;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Which golem has which number, also while it is in a chunk that is not loaded. Copies of a golem's item carry the same
 * number, and two computers with one number would write over each other's files.
 */
public final class LunarHolders extends SavedData {
    private static final String FILE = "thaumation_lunar_minds";
    private static final Codec<Map<String, UUID>> CODEC = Codec.unboundedMap(Codec.STRING, UUIDUtil.STRING_CODEC);

    private final Map<String, UUID> holders = new HashMap<>();

    public static LunarHolders of(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new Factory<>(LunarHolders::new, LunarHolders::load, null), FILE);
    }

    private static LunarHolders load(CompoundTag tag, HolderLookup.Provider registries) {
        LunarHolders holders = new LunarHolders();
        CODEC.parse(NbtOps.INSTANCE, tag.get("holders")).resultOrPartial().ifPresent(holders.holders::putAll);
        return holders;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("holders", CODEC.encodeStart(NbtOps.INSTANCE, holders).getOrThrow());
        return tag;
    }

    /** False when another golem has this number. */
    public boolean take(int number, Entity golem) {
        UUID holder = holders.putIfAbsent(Integer.toString(number), golem.getUUID());
        if (holder == null) {
            setDirty();
        }
        return holder == null || holder.equals(golem.getUUID());
    }

    void letGo(int number, Entity golem) {
        if (holders.remove(Integer.toString(number), golem.getUUID())) {
            setDirty();
        }
    }
}
