package thaumation.storage;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/**
 * Contents of one broken storm, saved with the world. The item only carries the id, so it stays
 * small, and a copied item can't copy the contents: the first one placed takes them.
 */
public final class PackedStorm extends SavedData {
    private static final Factory<PackedStorm> FACTORY =
            new Factory<>(PackedStorm::new, (tag, registries) -> new PackedStorm(tag));

    private CompoundTag contents;

    private PackedStorm() {
        this(new CompoundTag());
    }

    private PackedStorm(CompoundTag contents) {
        this.contents = contents;
    }

    /** Moves the contents out of the storm and writes them to disk at once. */
    public static Packed pack(MinecraftServer server, StormContents from) {
        UUID id = UUID.randomUUID();
        Packed packed = new Packed(id, from.vault().kinds() + from.unreadableKinds(), from.vault().total());
        CompoundTag tag = new CompoundTag();
        from.save(tag, server.registryAccess());
        PackedStorm storm = new PackedStorm(tag);
        storm.setDirty();
        DimensionDataStorage storage = server.overworld().getDataStorage();
        storage.set(fileName(id), storm);
        from.clear();
        // The chunk may be saved without the block before the next autosave.
        storage.save();
        return packed;
    }

    /** Returns the contents once; null if they were taken before. */
    @Nullable
    public static CompoundTag take(MinecraftServer server, UUID id) {
        PackedStorm storm = server.overworld().getDataStorage().get(FACTORY, fileName(id));
        if (storm == null || storm.contents.isEmpty()) {
            return null;
        }
        CompoundTag tag = storm.contents;
        storm.contents = new CompoundTag();
        storm.setDirty();
        return tag;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(contents);
    }

    private static String fileName(UUID id) {
        return "thaumation_" + id;
    }
}
